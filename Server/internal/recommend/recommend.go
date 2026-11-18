// Package recommend: gợi ý quán cho món vừa nhận diện (N8). Quy tắc viết tay, không dùng AI, công thức và cách
// chọn lý do ghi y nguyên trong docs/goi-y-quan.txt (để đưa vào báo cáo). Đổi công thức ở đây thì sửa file đó.
package recommend

import (
	"math"
	"sort"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
)

// Params: trọng số 3 thành phần (tự chia lại cho tổng = 1), hằng số Bayes C, quãng giảm điểm khoảng cách D0 (mét).
// Đọc từ biến môi trường RECOMMEND_* (config.go); để trống thì dùng Default.
type Params struct {
	WRating, WPopularity, WDistance float64
	C, D0                           float64
}

var Default = Params{WRating: 0.5, WPopularity: 0.2, WDistance: 0.3, C: 5, D0: 1500}

// Ngưỡng chọn lý do (reason), xem docs/goi-y-quan.txt
const (
	nearM          = 1000.0 // "gần": trong 1 km
	topRating      = 4.2    // "điểm cao": điểm Bayes từ 4,2 sao
	topMinRatingsN = 5      // ... và có ít nhất 5 đánh giá (quán chưa ai chấm không được gọi là điểm cao)
)

// Candidate: quán có món trong thực đơn. DistanceM < 0 = không biết vị trí người dùng.
type Candidate struct {
	StoreID     uint
	Name        string
	Address     string
	Latitude    float64
	Longitude   float64
	Rating      float64 // 0..5, trung bình đánh giá
	RatingCount int
	OpenTime    clock.Clock
	CloseTime   clock.Clock
	DistanceM   float64
}

type Parts struct {
	Rating     float64  `json:"rating"`
	Popularity float64  `json:"popularity"`
	Distance   *float64 `json:"distance,omitempty"` // không có vị trí thì bỏ thành phần này
}

type Item struct {
	StoreID     uint    `json:"store_id"`
	Name        string  `json:"name"`
	Address     string  `json:"address"`
	Latitude    float64 `json:"latitude"`
	Longitude   float64 `json:"longitude"`
	DistanceM   *int    `json:"distance_m"`
	OpenNow     bool    `json:"open_now"`
	Rating      float64 `json:"rating"`
	RatingCount int     `json:"rating_count"`
	Score       float64 `json:"score"`
	Parts       Parts   `json:"parts"`
	Reason      string  `json:"reason"` // near_and_top_rated | top_rated | nearest | popular
	BayesRating float64 `json:"bayes_rating"`
	score       float64 // chưa làm tròn, để xếp hạng
}

// Weights: trọng số thật đã dùng (không có vị trí thì chỉ còn rating + popularity, chia lại cho tổng = 1)
func (p Params) Weights(hasLocation bool) map[string]float64 {
	wd := p.WDistance
	if !hasLocation {
		wd = 0
	}
	sum := p.WRating + p.WPopularity + wd
	if sum <= 0 {
		return Default.Weights(hasLocation)
	}
	w := map[string]float64{"rating": p.WRating / sum, "popularity": p.WPopularity / sum}
	if hasLocation {
		w["distance"] = wd / sum
	}
	return w
}

// Rank chấm điểm và xếp hạng. m = điểm trung bình mọi quán đã có đánh giá (prior của trung bình Bayes).
// Thứ tự: quán đang mở trước, rồi điểm cao trước, rồi gần trước, rồi store_id.
func Rank(cands []Candidate, m float64, hasLocation bool, p Params, now time.Time) []Item {
	w := p.Weights(hasLocation)
	nMax := 0
	for _, c := range cands {
		nMax = max(nMax, c.RatingCount)
	}
	items := make([]Item, 0, len(cands))
	for _, c := range cands {
		n := float64(c.RatingCount)
		bayes := (p.C*m + c.Rating*n) / (p.C + n)
		it := Item{
			StoreID: c.StoreID, Name: c.Name, Address: c.Address, Latitude: c.Latitude, Longitude: c.Longitude,
			OpenNow: store.IsOpen(c.OpenTime, c.CloseTime, now), Rating: c.Rating, RatingCount: c.RatingCount,
			BayesRating: round(bayes, 3),
		}
		parts := Parts{Rating: bayes / 5}
		if nMax > 0 {
			parts.Popularity = math.Log1p(n) / math.Log1p(float64(nMax))
		}
		it.score = w["rating"]*parts.Rating + w["popularity"]*parts.Popularity
		near := false
		if hasLocation {
			d := math.Exp(-c.DistanceM / p.D0)
			parts.Distance = &d
			it.score += w["distance"] * d
			dm := int(math.Round(c.DistanceM))
			it.DistanceM = &dm
			near = c.DistanceM <= nearM
		}
		top := bayes >= topRating && c.RatingCount >= topMinRatingsN
		switch {
		case near && top:
			it.Reason = "near_and_top_rated"
		case top:
			it.Reason = "top_rated"
		case near:
			it.Reason = "nearest"
		default:
			it.Reason = "popular"
		}
		it.Score = round(it.score, 3)
		it.Parts = Parts{Rating: round(parts.Rating, 3), Popularity: round(parts.Popularity, 3)}
		if parts.Distance != nil {
			d := round(*parts.Distance, 3)
			it.Parts.Distance = &d
		}
		items = append(items, it)
	}
	sort.SliceStable(items, func(i, j int) bool {
		a, b := items[i], items[j]
		if a.OpenNow != b.OpenNow {
			return a.OpenNow
		}
		if a.score != b.score {
			return a.score > b.score
		}
		if a.DistanceM != nil && b.DistanceM != nil && *a.DistanceM != *b.DistanceM {
			return *a.DistanceM < *b.DistanceM
		}
		return a.StoreID < b.StoreID
	})
	return items
}

func round(v float64, digits int) float64 {
	f := math.Pow(10, float64(digits))
	return math.Round(v*f) / f
}
