// Package stats: thống kê lượt quét và xuất dữ liệu phản hồi cho AI (N9), chỉ cho admin.
//
//	GET /admin/stats/scans?from=YYYY-MM-DD&to=YYYY-MM-DD           -> số liệu cho trang "Thống kê" và chương 6 báo cáo
//	GET /admin/feedback/export?from=&to=&max_confidence=0.6         -> zip ảnh + labels.csv để người dùng train lại model
//
// Món của 1 lượt quét = món người dùng đã xác nhận; chưa xác nhận thì món hạng 1 khi nhận diện được (giống "food" của N2).
// "Báo sai" = người dùng xác nhận món khác món hạng 1 (POST /scans/:id/confirm).
package stats

import (
	"archive/zip"
	"encoding/csv"
	"fmt"
	"io"
	"log"
	"math"
	"net/http"
	"path"
	"sort"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

const day = "2006-01-02"

type Handler struct {
	db        *gorm.DB
	images    *upload.Uploader
	threshold float64 // AI_MIN_CONFIDENCE: ngưỡng của lượt quét không lưu ngưỡng (scans.threshold NULL)
	now       func() time.Time
}

func NewHandler(db *gorm.DB, images *upload.Uploader, threshold float64) *Handler {
	return &Handler{db: db, images: images, threshold: threshold, now: time.Now}
}

type Query struct {
	From          string   `form:"from" binding:"omitempty,datetime=2006-01-02"`
	To            string   `form:"to" binding:"omitempty,datetime=2006-01-02"`
	MaxConfidence *float64 `form:"max_confidence" binding:"omitempty,min=0,max=1"`
}

// khoảng ngày [from, to] theo giờ máy chủ; mặc định 30 ngày gần nhất
func (h *Handler) span(q Query) (from, to time.Time) {
	to = h.now()
	if q.To != "" {
		to, _ = time.ParseInLocation(day, q.To, time.Local)
	}
	to = time.Date(to.Year(), to.Month(), to.Day(), 0, 0, 0, 0, time.Local)
	from = to.AddDate(0, 0, -29)
	if q.From != "" {
		from, _ = time.ParseInLocation(day, q.From, time.Local)
	}
	return from, to
}

type foodRef struct {
	FoodID uint   `json:"food_id"`
	Label  string `json:"label"`
	Name   string `json:"name"`
}

// row: 1 lượt quét đã gắn tên món
type row struct {
	scan.Scan
	top      []scan.ScanResult // theo rank
	conf     float64           // độ tin cậy hạng 1 (0 nếu AI không trả món nào khớp bảng foods)
	predict  *foodRef          // món hạng 1
	actual   *foodRef          // món đã xác nhận
	resolved *foodRef          // món của lượt quét (xác nhận > hạng 1 khi nhận diện được)
}

// load: 3 truy vấn (lượt quét, kết quả top-5, món)
func (h *Handler) load(from, to time.Time) ([]row, map[uint]*foodRef, error) {
	var scans []scan.Scan
	// rank là từ khoá của MySQL 8: để GORM tự đặt trong dấu ` (giống scan.preloadResults)
	err := h.db.Preload("ScanResults", func(tx *gorm.DB) *gorm.DB { return tx.Order(clause.OrderByColumn{Column: clause.Column{Name: "rank"}}) }).
		Where("created_at >= ? AND created_at < ?", from, to.AddDate(0, 0, 1)).Order("created_at").Find(&scans).Error
	if err != nil {
		return nil, nil, err
	}
	ids := map[uint]bool{}
	for _, s := range scans {
		for _, r := range s.ScanResults {
			ids[r.FoodID] = true
		}
		if s.ConfirmedFoodID != nil {
			ids[*s.ConfirmedFoodID] = true
		}
	}
	foods := map[uint]*foodRef{}
	if len(ids) > 0 {
		var list []food.Food
		keys := make([]uint, 0, len(ids))
		for id := range ids {
			keys = append(keys, id)
		}
		if err := h.db.Select("food_id", "label", "name").Where("food_id IN ?", keys).Find(&list).Error; err != nil {
			return nil, nil, err
		}
		for _, f := range list {
			foods[f.FoodID] = &foodRef{FoodID: f.FoodID, Label: f.Label, Name: f.Name}
		}
	}
	rows := make([]row, len(scans))
	for i, s := range scans {
		r := row{Scan: s, top: s.ScanResults}
		for _, res := range s.ScanResults {
			if res.Rank == 1 {
				r.conf, r.predict = res.Confidence, foods[res.FoodID]
			}
		}
		if s.ConfirmedFoodID != nil {
			r.actual = foods[*s.ConfirmedFoodID]
		}
		switch {
		case r.actual != nil:
			r.resolved = r.actual
		case r.predict != nil && r.conf >= scan.EffectiveThreshold(r.Threshold, h.threshold):
			r.resolved = r.predict
		}
		rows[i] = r
	}
	return rows, foods, nil
}

type dayCount struct {
	Date  string `json:"date"`
	Count int    `json:"count"`
}

type foodCount struct {
	foodRef
	Count int `json:"count"`
}

type bucket struct {
	From  float64 `json:"from"`
	To    float64 `json:"to"`
	Count int     `json:"count"`
}

type correction struct {
	Predicted foodRef `json:"predicted"`
	Actual    foodRef `json:"actual"`
	Count     int     `json:"count"`
}

type duration struct {
	Count  int     `json:"count"`
	Mean   float64 `json:"mean_s"`
	Median float64 `json:"median_s"`
}

type Stats struct {
	From           string         `json:"from"`
	To             string         `json:"to"`
	Threshold      float64        `json:"threshold"` // của lượt mới nhất trong khoảng; không có lượt: AI_MIN_CONFIDENCE
	Total          int            `json:"total"`
	ByDay          []dayCount     `json:"by_day"` // đủ mọi ngày trong khoảng, ngày không có lượt = 0
	BySource       map[string]int `json:"by_source"`
	Recognized     int            `json:"recognized"`
	NotRecognized  int            `json:"not_recognized"`
	RecognizedRate float64        `json:"recognized_rate"`
	TopFoods       []foodCount    `json:"top_foods"`
	Confidence     []bucket       `json:"confidence_histogram"` // 10 khoảng 0,0–1,0 của độ tin cậy hạng 1
	Duration       *duration      `json:"duration"`             // từ lúc bấm Quét tới lúc chốt; null khi chưa có lượt nào ghi started_at
	Confirmed      int            `json:"confirmed"`            // lượt người dùng đã xác nhận món
	Corrections    []correction   `json:"corrections"`          // cặp báo sai: món AI đoán -> món người dùng chọn
	CorrectionRate *float64       `json:"correction_rate"`      // báo sai / đã xác nhận
}

func compute(rows []row, from, to time.Time, threshold float64) Stats {
	st := Stats{From: from.Format(day), To: to.Format(day), Threshold: threshold, Total: len(rows), BySource: map[string]int{},
		TopFoods: []foodCount{}, Corrections: []correction{}}
	perDay := map[string]int{}
	topCount := map[uint]int{}
	pairs := map[[2]uint]int{}
	var secs []float64
	st.Confidence = make([]bucket, 10)
	for i := range st.Confidence {
		st.Confidence[i] = bucket{From: float64(i) / 10, To: float64(i+1) / 10}
	}
	for _, r := range rows {
		perDay[r.CreatedAt.In(time.Local).Format(day)]++
		st.BySource[string(r.Source)]++
		if r.predict != nil && r.conf >= scan.EffectiveThreshold(r.Threshold, threshold) {
			st.Recognized++
		} else {
			st.NotRecognized++
		}
		st.Confidence[min(9, int(r.conf*10))].Count++
		if r.resolved != nil {
			topCount[r.resolved.FoodID]++
		}
		if r.actual != nil {
			st.Confirmed++
			if r.predict != nil && r.predict.FoodID != r.actual.FoodID {
				pairs[[2]uint{r.predict.FoodID, r.actual.FoodID}]++
			}
		}
		if r.StartedAt != nil && !r.CreatedAt.Before(*r.StartedAt) {
			secs = append(secs, r.CreatedAt.Sub(*r.StartedAt).Seconds())
		}
	}
	// Nhận diện được / "Chưa rõ" ở trên theo ngưỡng lưu ở từng lượt; số báo lên là ngưỡng lượt mới nhất (rows theo created_at)
	if len(rows) > 0 {
		st.Threshold = scan.EffectiveThreshold(rows[len(rows)-1].Threshold, threshold)
	}
	for d := from; !d.After(to); d = d.AddDate(0, 0, 1) {
		st.ByDay = append(st.ByDay, dayCount{Date: d.Format(day), Count: perDay[d.Format(day)]})
	}
	if st.Total > 0 {
		st.RecognizedRate = round(float64(st.Recognized) / float64(st.Total))
	}
	foods := map[uint]*foodRef{}
	for _, r := range rows {
		for _, f := range []*foodRef{r.predict, r.actual, r.resolved} {
			if f != nil {
				foods[f.FoodID] = f
			}
		}
	}
	for id, n := range topCount {
		st.TopFoods = append(st.TopFoods, foodCount{*foods[id], n})
	}
	sort.Slice(st.TopFoods, func(i, j int) bool {
		a, b := st.TopFoods[i], st.TopFoods[j]
		return a.Count > b.Count || a.Count == b.Count && a.FoodID < b.FoodID
	})
	if len(st.TopFoods) > 10 {
		st.TopFoods = st.TopFoods[:10]
	}
	for k, n := range pairs {
		st.Corrections = append(st.Corrections, correction{*foods[k[0]], *foods[k[1]], n})
	}
	sort.Slice(st.Corrections, func(i, j int) bool {
		a, b := st.Corrections[i], st.Corrections[j]
		if a.Count != b.Count {
			return a.Count > b.Count
		}
		return a.Predicted.Label+a.Actual.Label < b.Predicted.Label+b.Actual.Label
	})
	if st.Confirmed > 0 {
		wrong := 0
		for _, c := range st.Corrections {
			wrong += c.Count
		}
		rate := round(float64(wrong) / float64(st.Confirmed))
		st.CorrectionRate = &rate
	}
	if len(secs) > 0 {
		sort.Float64s(secs)
		sum := 0.0
		for _, s := range secs {
			sum += s
		}
		med := secs[len(secs)/2]
		if len(secs)%2 == 0 {
			med = (secs[len(secs)/2-1] + secs[len(secs)/2]) / 2
		}
		st.Duration = &duration{Count: len(secs), Mean: round(sum / float64(len(secs))), Median: round(med)}
	}
	return st
}

func round(v float64) float64 { return math.Round(v*1000) / 1000 }

func (h *Handler) query(c *gin.Context) (Query, time.Time, time.Time, bool) {
	var q Query
	if err := c.ShouldBindQuery(&q); err != nil {
		httpx.BindError(c, err)
		return q, time.Time{}, time.Time{}, false
	}
	from, to := h.span(q)
	if from.After(to) {
		c.JSON(http.StatusBadRequest, gin.H{"error": "from must not be after to"})
		return q, from, to, false
	}
	return q, from, to, true
}

// GET /admin/stats/scans
func (h *Handler) Scans(c *gin.Context) {
	_, from, to, ok := h.query(c)
	if !ok {
		return
	}
	rows, _, err := h.load(from, to)
	if err != nil {
		internal(c, err)
		return
	}
	c.JSON(http.StatusOK, compute(rows, from, to, h.threshold))
}

// GET /admin/feedback/export: lượt bị báo sai + lượt có độ tin cậy hạng 1 < max_confidence (mặc định 0,6).
// zip: images/<scan_id>.<đuôi> + labels.csv (scan_id, source, time, predicted_label, confidence, user_label, top5).
// Ảnh không đọc được (đã xoá, nơi lưu khác) thì bỏ qua ảnh, vẫn giữ dòng CSV.
func (h *Handler) Export(c *gin.Context) {
	q, from, to, ok := h.query(c)
	if !ok {
		return
	}
	maxConf := 0.6
	if q.MaxConfidence != nil {
		maxConf = *q.MaxConfidence
	}
	rows, foods, err := h.load(from, to)
	if err != nil {
		internal(c, err)
		return
	}
	var picked []row
	for _, r := range rows {
		wrong := r.actual != nil && (r.predict == nil || r.predict.FoodID != r.actual.FoodID)
		if wrong || r.conf < maxConf {
			picked = append(picked, r)
		}
	}
	c.Header("Content-Type", "application/zip")
	c.Header("Content-Disposition", fmt.Sprintf(`attachment; filename="phan-hoi-ai_%s_%s.zip"`, from.Format(day), to.Format(day)))
	zw := zip.NewWriter(c.Writer)
	for _, r := range picked {
		if err := h.addImage(c, zw, r); err != nil {
			log.Printf("stats: bo qua anh scan %d: %v", r.ScanID, err)
		}
	}
	f, err := zw.Create("labels.csv")
	if err == nil {
		err = writeCSV(f, picked, foods)
	}
	if err == nil {
		err = zw.Close()
	}
	if err != nil {
		log.Printf("stats: ghi zip loi: %v", err) // đã gửi header, chỉ ghi log được
	}
}

func (h *Handler) addImage(c *gin.Context, zw *zip.Writer, r row) error {
	src, err := h.images.Open(c.Request.Context(), r.ImageURL)
	if err != nil {
		return err
	}
	defer src.Close()
	ext := strings.ToLower(path.Ext(r.ImageURL))
	if ext == "" || len(ext) > 5 {
		ext = ".jpg"
	}
	dst, err := zw.Create(fmt.Sprintf("images/%d%s", r.ScanID, ext))
	if err != nil {
		return err
	}
	_, err = io.Copy(dst, src)
	return err
}

// top5: "label:độ tin cậy" theo hạng, ngăn bởi |
func writeCSV(w io.Writer, rows []row, foods map[uint]*foodRef) error {
	cw := csv.NewWriter(w)
	cw.Write([]string{"scan_id", "source", "time", "predicted_label", "confidence", "user_label", "top5"})
	label := func(f *foodRef) string {
		if f == nil {
			return ""
		}
		return f.Label
	}
	for _, r := range rows {
		top := make([]string, 0, len(r.top))
		for _, t := range r.top {
			top = append(top, fmt.Sprintf("%s:%.4f", label(foods[t.FoodID]), t.Confidence))
		}
		cw.Write([]string{strconv.FormatUint(uint64(r.ScanID), 10), string(r.Source), r.CreatedAt.Format(time.RFC3339), label(r.predict),
			strconv.FormatFloat(r.conf, 'f', 4, 64), label(r.actual), strings.Join(top, "|")})
	}
	cw.Flush()
	return cw.Error()
}

func internal(c *gin.Context, err error) {
	log.Printf("stats: %v", err)
	c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
}
