package scan

import (
	"context"
	"errors"
	"fmt"
	"log"
	"sort"

	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
)

const topK = 5 // số kết quả dự đoán giữ lại cho mỗi lần scan

var (
	ErrScanNotFound  = errors.New("scan not found")
	ErrAIUnavailable = errors.New("AI service unavailable")
	ErrUnknownLabel  = errors.New("unknown food label")
)

type Service struct {
	repo      *Repository
	foods     *food.Reponsitory
	ai        *aiclient.Client
	threshold float64 // AI_MIN_CONFIDENCE
}

func NewService(repo *Repository, foods *food.Reponsitory, ai *aiclient.Client, threshold float64) *Service {
	return &Service{repo: repo, foods: foods, ai: ai, threshold: threshold}
}

// Create: ảnh tải lên từ app, gửi sang AI (server.py) lấy top-5 rồi lưu.
// Ảnh đã được handler tải lên R2; lỗi thì handler xoá ảnh đó.
func (s *Service) Create(ctx context.Context, in CreateInput) (*Response, error) {
	preds, err := s.ai.Predict(ctx, in.Image)
	if err != nil {
		log.Printf("scan: goi AI loi: %v", err)
		return nil, ErrAIUnavailable
	}
	return s.Record(in, preds)
}

// Record lưu scan với kết quả AI có sẵn, đổi label thành món ăn.
// Camera ESP32 gọi thẳng hàm này: demo_web.py đã chốt món trên 6 khung liên tiếp, Go không gọi AI lần 2
// nên con số trong DB đúng bằng con số lúc chốt.
func (s *Service) Record(in CreateInput, preds []aiclient.Prediction) (*Response, error) {
	sort.SliceStable(preds, func(i, j int) bool { return preds[i].Confidence > preds[j].Confidence })

	labels := make([]string, len(preds))
	for i, p := range preds {
		labels[i] = p.Label
	}
	foods, err := s.foods.FindByLabels(labels)
	if err != nil {
		return nil, err
	}
	byLabel := make(map[string]food.Food, len(foods))
	names := make(map[uint]string, len(foods))
	for _, f := range foods {
		byLabel[f.Label] = f
		names[f.FoodID] = f.Name
	}
	var missing []string
	for _, l := range labels {
		if _, ok := byLabel[l]; !ok {
			missing = append(missing, l)
		}
	}
	if len(missing) > 0 {
		// thường do gõ sai cột Label của món trên web admin: dự đoán đó bị bỏ qua
		log.Printf("scan: label AI tra ve chua co trong bang foods: %v", missing)
	}
	// camera đã chốt món nào thì scan phải là món đó, không đẩy món hạng 2 lên đầu
	if in.Source == ESP32 && len(preds) > 0 {
		if _, ok := byLabel[preds[0].Label]; !ok {
			return nil, fmt.Errorf("%w: %s", ErrUnknownLabel, preds[0].Label)
		}
	}

	sc := &Scan{
		UserID:    in.UserID,
		DeviceID:  in.DeviceID,
		ImageURL:  in.ImageURL,
		Source:    in.Source,
		Latitude:  in.Latitude,
		Longitude: in.Longitude,
	}
	seen := make(map[uint]bool, len(foods))
	for _, p := range preds {
		f, ok := byLabel[p.Label]
		if !ok || seen[f.FoodID] { // AI trả trùng label thì giữ lần có confidence cao nhất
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

	if err := s.repo.Create(sc); err != nil {
		return nil, err
	}
	res := s.toResponse(sc, names)
	return &res, nil
}

// foodNames lấy tên món cho các id (1 query cho tất cả)
func (s *Service) foodNames(ids []uint) (map[uint]string, error) {
	foods, err := s.foods.FindByIDs(ids)
	if err != nil {
		return nil, err
	}
	names := make(map[uint]string, len(foods))
	for _, f := range foods {
		names[f.FoodID] = f.Name
	}
	return names, nil
}

func resultFoodIDs(scans []Scan) []uint {
	var ids []uint
	for _, sc := range scans {
		for _, r := range sc.ScanResults {
			ids = append(ids, r.FoodID)
		}
	}
	return ids
}

func (s *Service) toResponse(sc *Scan, names map[uint]string) Response {
	results := make([]ResultItem, len(sc.ScanResults))
	for i, r := range sc.ScanResults {
		results[i] = ResultItem{
			Rank:       r.Rank,
			FoodID:     r.FoodID,
			FoodName:   names[r.FoodID],
			Confidence: r.Confidence,
		}
	}
	return Response{
		ScanID:          sc.ScanID,
		UserID:          sc.UserID,
		DeviceID:        sc.DeviceID,
		ImageURL:        sc.ImageURL,
		Source:          sc.Source,
		Latitude:        sc.Latitude,
		Longitude:       sc.Longitude,
		ConfirmedFoodID: sc.ConfirmedFoodID,
		ConfirmedAt:     sc.ConfirmedAt,
		CreatedAt:       sc.CreatedAt,
		Results:         results,
		// ngưỡng > 0,5 nên khi món AI đoán đầu bị bỏ (label lạ), món còn lại không thể đạt ngưỡng (tổng xác suất = 1)
		Recognized: len(sc.ScanResults) > 0 && sc.ScanResults[0].Confidence >= s.threshold,
		Threshold:  s.threshold,
	}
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
	names, err := s.foodNames(resultFoodIDs([]Scan{*sc}))
	if err != nil {
		return nil, err
	}
	res := s.toResponse(sc, names)
	return &res, nil
}

func (s *Service) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	scans, total, err := s.repo.List(userID, q.DeviceID, (q.Page-1)*q.Size, q.Size)
	if err != nil {
		return nil, err
	}
	names, err := s.foodNames(resultFoodIDs(scans))
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(scans))
	for i := range scans {
		items[i] = s.toResponse(&scans[i], names)
	}
	return &ListResponse{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

// Confirm: user chọn món đúng (được chọn món khác nếu AI đoán sai). Đây là nguồn dữ liệu cho Accuracy.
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

// Accuracy: độ chính xác của AI theo từng món, lấy món người dùng xác nhận làm đáp án (web admin).
func (s *Service) Accuracy(source SourceType) (*AccuracyResponse, error) {
	cells, err := s.repo.accuracyCells(source)
	if err != nil {
		return nil, err
	}
	res := &AccuracyResponse{Threshold: s.threshold, Dishes: []DishAccuracy{}, Confusions: []Confusion{}}
	dishes := map[uint]*DishAccuracy{}
	dish := func(id uint) *DishAccuracy {
		if dishes[id] == nil {
			dishes[id] = &DishAccuracy{FoodID: id}
		}
		return dishes[id]
	}
	confSum := map[uint]float64{}
	for _, c := range cells {
		res.Total += c.N
		if c.Truth == nil {
			if c.Pred != nil {
				dish(*c.Pred).Pending += c.N
			}
			continue
		}
		res.Confirmed += c.N
		truth := dish(*c.Truth)
		truth.Confirmed += c.N
		if c.Pred != nil {
			pred := dish(*c.Pred)
			pred.Predicted += c.N
			confSum[*c.Pred] += c.ConfSum
			if *c.Pred == *c.Truth {
				truth.Correct += c.N
				res.Correct += c.N
				continue
			}
		}
		res.Confusions = append(res.Confusions, Confusion{TruthFoodID: *c.Truth, PredFoodID: c.Pred, Count: c.N})
	}

	ids := make([]uint, 0, len(dishes))
	for id := range dishes {
		ids = append(ids, id)
	}
	names, err := s.foodNames(ids)
	if err != nil {
		return nil, err
	}
	for _, d := range dishes {
		d.FoodName = names[d.FoodID]
		if d.Predicted > 0 {
			d.AvgConfidence = confSum[d.FoodID] / float64(d.Predicted)
		}
		res.Dishes = append(res.Dishes, *d)
	}
	sort.Slice(res.Dishes, func(i, j int) bool {
		a, b := res.Dishes[i], res.Dishes[j]
		if a.Confirmed != b.Confirmed {
			return a.Confirmed > b.Confirmed
		}
		return a.FoodName < b.FoodName
	})
	sort.SliceStable(res.Confusions, func(i, j int) bool { return res.Confusions[i].Count > res.Confusions[j].Count })
	if len(res.Confusions) > 10 {
		res.Confusions = res.Confusions[:10]
	}
	for i := range res.Confusions {
		c := &res.Confusions[i]
		c.TruthName = names[c.TruthFoodID]
		if c.PredFoodID != nil {
			c.PredName = names[*c.PredFoodID]
		}
	}
	return res, nil
}
