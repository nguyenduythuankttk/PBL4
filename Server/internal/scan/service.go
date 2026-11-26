package scan

import (
	"context"
	"encoding/json"
	"errors"
	"log"
	"sort"
	"strings"

	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
)

const topK = 5 // số kết quả dự đoán giữ lại cho mỗi lần scan

var (
	ErrScanNotFound  = errors.New("scan not found")
	ErrAIUnavailable = errors.New("AI service unavailable")
	// field "predictions" của POST /devices/recognitions sai định dạng
	ErrInvalidPredictions = errors.New("predictions must be a JSON array of 1 to 10 {label, confidence 0..1}")
)

type Service struct {
	repo  *Repository
	foods *food.Reponsitory
	ai    *aiclient.Client
	// minConfidence: dự đoán cao nhất thấp hơn mức này thì scan là "không nhận diện được" (AI_MIN_CONFIDENCE)
	minConfidence float64
}

func NewService(repo *Repository, foods *food.Reponsitory, ai *aiclient.Client, minConfidence float64) *Service {
	return &Service{repo: repo, foods: foods, ai: ai, minConfidence: minConfidence}
}

// Create đổi label thành món ăn rồi lưu scan. Có 2 nguồn dự đoán:
//   - in.Predictions có sẵn (luồng stream): AI service đã chốt món qua nhiều khung, lưu đúng các con số đó.
//     Không gọi lại AI: đoán lần 2 trên ảnh đã nén cho con số khác, có khi ra món khác với món đã chốt.
//   - in.Predictions rỗng (ảnh chụp 1 lần từ app / nút chụp ESP32): gửi ảnh sang AI.
//
// Ảnh đã được handler tải lên R2; lỗi thì handler xoá ảnh đó.
func (s *Service) Create(ctx context.Context, in CreateInput) (*Response, error) {
	preds := in.Predictions
	if len(preds) == 0 {
		result, err := s.ai.PredictWithModel(ctx, in.Image)
		if err != nil {
			log.Printf("scan: goi AI loi: %v", err)
			return nil, ErrAIUnavailable
		}
		preds, in.ModelMetadata = result.Predictions, result.ModelMetadata
	}
	sort.SliceStable(preds, func(i, j int) bool { return preds[i].Confidence > preds[j].Confidence })

	// AI trả về label -> đổi sang món ăn. Label chưa có trong bảng foods thì bỏ qua.
	labels := make([]string, len(preds))
	for i, p := range preds {
		labels[i] = p.Label
	}
	foods, err := s.foods.FindByLabels(labels)
	if err != nil {
		return nil, err
	}
	byLabel := make(map[string]food.Food, len(foods))
	for _, f := range foods {
		byLabel[f.Label] = f
	}

	sc := &Scan{
		UserID:          in.UserID,
		DeviceID:        in.DeviceID,
		ImageURL:        in.ImageURL,
		Source:          in.Source,
		Latitude:        in.Latitude,
		Longitude:       in.Longitude,
		FramesConfirmed: in.FramesConfirmed,
		StartedAt:       in.StartedAt,
		Threshold:       in.Threshold,
		ModelVersion:    in.ModelVersion,
	}
	seen := make(map[uint]bool, len(foods))
	var unknown []string // label AI trả về mà bảng foods chưa có
	for _, p := range preds {
		f, ok := byLabel[p.Label]
		if !ok {
			unknown = append(unknown, p.Label)
			continue
		}
		if seen[f.FoodID] { // AI trả trùng label thì giữ lần có confidence cao nhất
			continue
		}
		seen[f.FoodID] = true
		sc.ScanResults = append(sc.ScanResults, ScanResult{
			Rank:       uint(len(sc.ScanResults) + 1),
			FoodID:     f.FoodID,
			Confidence: p.Confidence,
		})
		if len(sc.ScanResults) == topK {
			break
		}
	}
	// Dự đoán bị bỏ vì label không khớp trước đây không để lại dấu vết: app chỉ thấy "không có kết quả".
	// Ghi log để biết lỗi nằm ở dữ liệu (cột Label trên web admin gõ sai / chưa nhập món), không phải ở AI.
	if len(unknown) > 0 {
		log.Printf("scan: AI tra label chua co trong bang foods, da bo qua: %q (kiem tra cot Label cua mon tren web admin)", unknown)
	}

	if err := s.repo.Create(sc); err != nil {
		return nil, err
	}
	return s.response(sc)
}

// response: 1 scan -> Response (tra món: 3 query)
func (s *Service) response(sc *Scan) (*Response, error) {
	foods, err := s.foodsOf([]Scan{*sc})
	if err != nil {
		return nil, err
	}
	res := s.toResponse(sc, foods)
	return &res, nil
}

// foodsOf lấy món (kèm bản dịch, dị ứng) cho mọi kết quả + món đã xác nhận của các scan: 3 query cho cả trang
func (s *Service) foodsOf(scans []Scan) (map[uint]*food.Food, error) {
	var ids []uint
	for _, sc := range scans {
		for _, r := range sc.ScanResults {
			ids = append(ids, r.FoodID)
		}
		if sc.ConfirmedFoodID != nil {
			ids = append(ids, *sc.ConfirmedFoodID)
		}
	}
	foods, err := s.foods.FindByIDs(ids)
	if err != nil {
		return nil, err
	}
	byID := make(map[uint]*food.Food, len(foods))
	for i := range foods {
		byID[foods[i].FoodID] = &foods[i]
	}
	return byID, nil
}

// recognized so kết quả hạng 1 với ngưỡng của lượt quét.
func recognized(results []ScanResult, threshold float64) bool {
	for _, r := range results {
		if r.Rank == 1 {
			return r.Confidence >= threshold
		}
	}
	return false
}

func (svc *Service) toResponse(s *Scan, foods map[uint]*food.Food) Response {
	results := make([]ResultItem, len(s.ScanResults))
	for i, r := range s.ScanResults {
		results[i] = ResultItem{
			Rank:       r.Rank,
			FoodID:     r.FoodID,
			Confidence: r.Confidence,
		}
		if f := foods[r.FoodID]; f != nil {
			results[i].FoodName = f.Name // giữ tên vi như trước; tên 3 thứ tiếng ở "food"
		}
	}
	threshold := EffectiveThreshold(s.Threshold, svc.minConfidence)
	recognized := recognized(s.ScanResults, threshold)
	// food: món đã xác nhận; chưa xác nhận thì món hạng 1 khi nhận diện được; còn lại null
	var brief *food.Brief
	if s.ConfirmedFoodID != nil {
		if f := foods[*s.ConfirmedFoodID]; f != nil {
			brief = f.Brief()
		}
	} else if recognized {
		for _, r := range s.ScanResults {
			if f := foods[r.FoodID]; r.Rank == 1 && f != nil {
				brief = f.Brief()
			}
		}
	}
	return Response{
		Food:            brief,
		ScanID:          s.ScanID,
		UserID:          s.UserID,
		DeviceID:        s.DeviceID,
		ImageURL:        s.ImageURL,
		Source:          s.Source,
		Latitude:        s.Latitude,
		Longitude:       s.Longitude,
		ConfirmedFoodID: s.ConfirmedFoodID,
		ConfirmedAt:     s.ConfirmedAt,
		CreatedAt:       s.CreatedAt,
		Recognized:      recognized,
		Threshold:       threshold,
		ModelVersion:    s.ModelVersion,
		FramesConfirmed: s.FramesConfirmed,
		Results:         results,
	}
}

const maxPredictions = 10 // AI service gửi top-5; chừa dư, nhưng không nhận danh sách dài bất thường

// ParsePredictions đọc field "predictions" của POST /devices/recognitions:
// chuỗi JSON [{"label":"pho","confidence":0.92}, ...]. Dữ liệu này đi thẳng vào DB (không qua AI của server)
// nên kiểm tra kỹ: 1 đến maxPredictions phần tử, label không rỗng, confidence trong khoảng 0..1.
func ParsePredictions(raw string) ([]aiclient.Prediction, error) {
	var preds []aiclient.Prediction
	if err := json.Unmarshal([]byte(raw), &preds); err != nil {
		return nil, ErrInvalidPredictions
	}
	if len(preds) == 0 || len(preds) > maxPredictions {
		return nil, ErrInvalidPredictions
	}
	for i := range preds {
		preds[i].Label = strings.TrimSpace(preds[i].Label)
		if c := preds[i].Confidence; preds[i].Label == "" || len(preds[i].Label) > 255 || !(c >= 0 && c <= 1) {
			return nil, ErrInvalidPredictions
		}
	}
	return preds, nil
}

// findVisible: scan user không có quyền xem coi như không tồn tại (404, không lộ id hợp lệ)
func (s *Service) findVisible(id uint, userID uuid.UUID) (*Scan, error) {
	sc, err := s.repo.FindVisible(id, userID)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrScanNotFound
	}
	return sc, err
}

func (s *Service) Get(id uint, userID uuid.UUID) (*Response, error) {
	sc, err := s.findVisible(id, userID)
	if err != nil {
		return nil, err
	}
	return s.response(sc)
}

// List: userID = nil -> mọi scan (web admin)
func (s *Service) List(userID *uuid.UUID, q ListQuery) (*ListResponse, error) {
	scans, total, err := s.repo.List(userID, q.DeviceID, (q.Page-1)*q.Size, q.Size)
	if err != nil {
		return nil, err
	}
	foods, err := s.foodsOf(scans)
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(scans))
	for i := range scans {
		items[i] = s.toResponse(&scans[i], foods)
	}
	return &ListResponse{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

// Confirm: user chọn món đúng (được chọn món khác nếu AI đoán sai).
// Scan từ thiết bị chia sẻ: thành viên nào xác nhận cũng được, ai xác nhận sau thì ghi đè.
func (s *Service) Confirm(id uint, userID uuid.UUID, req *ConfirmRequest) (*Response, error) {
	if _, err := s.findVisible(id, userID); err != nil {
		return nil, err
	}
	ok, err := s.foods.FoodExist(req.FoodID)
	if err != nil {
		return nil, err
	}
	if !ok {
		return nil, food.ErrFoodNotFound
	}
	if err := s.repo.Confirm(id, req.FoodID); err != nil {
		return nil, err
	}
	return s.Get(id, userID)
}
