package store

import (
	"context"
	"errors"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"gorm.io/gorm"
)

type dailyCheckins struct {
	Date  string `json:"date"`
	Count int    `json:"count"`
}
type foodCount struct {
	FoodID uint   `json:"food_id"`
	Label  string `json:"label"`
	Name   string `json:"name"`
	Count  int    `json:"count"`
}

type storeStats struct {
	Range    string `json:"range"`
	From     string `json:"from"`
	To       string `json:"to"`
	Checkins struct {
		Total    int             `json:"total"`
		ByMethod map[string]int  `json:"by_method"`
		Daily    []dailyCheckins `json:"daily"`
	} `json:"checkins"`
	Rating struct {
		Average      float64     `json:"average"`
		Count        int         `json:"count"`
		Distribution map[int]int `json:"distribution"`
	} `json:"rating"`
	Visibility struct {
		Status     string     `json:"status"`
		MinReviews int        `json:"min_reviews"`
		MinRating  float64    `json:"min_rating"`
		HiddenAt   *time.Time `json:"hidden_at"`
	} `json:"visibility"`
	TopFoods []foodCount `json:"top_foods"`
}

// Stats ghép dữ liệu quán và check-in trong SQL với phân bố điểm từ kho đánh giá.
func (h *Handler) Stats(distribution func(context.Context, uint) (map[int]int, error)) gin.HandlerFunc {
	return func(c *gin.Context) {
		id, ok := httpx.ParseID(c, "id")
		if !ok {
			return
		}
		span := c.DefaultQuery("range", "7d")
		days := 7
		switch span {
		case "7d":
		case "30d":
			days = 30
		default:
			c.JSON(http.StatusBadRequest, gin.H{"error": "invalid range"})
			return
		}
		owner, _ := middleware.UserID(c)
		ctx := c.Request.Context()
		db := h.svc.repo.db.WithContext(ctx)
		var st Store
		err := db.Select("store_id, rating, rating_count, hidden_at").Where("store_id = ? AND owner_id = ?", id, owner).Take(&st).Error
		if errors.Is(err, gorm.ErrRecordNotFound) {
			err = ErrNoStore
		}
		if err != nil {
			respondError(c, err)
			return
		}
		result, err := dashboard(db, &st, span, days, time.Now(), food.PickLang(c))
		if err == nil {
			result.Rating.Distribution, err = distribution(ctx, id)
		}
		if err != nil {
			respondError(c, err)
			return
		}
		c.JSON(http.StatusOK, result)
	}
}

func dashboard(db *gorm.DB, st *Store, span string, days int, now time.Time, lang string) (*storeStats, error) {
	today := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, now.Location())
	start, end := today.AddDate(0, 0, 1-days), today.AddDate(0, 0, 1)
	res := &storeStats{Range: span, From: start.Format(time.DateOnly), To: today.Format(time.DateOnly), TopFoods: []foodCount{}}
	res.Rating.Average, res.Rating.Count = st.Rating, st.RatingCount
	res.Visibility.HiddenAt, res.Visibility.MinRating, res.Visibility.MinReviews = st.HiddenAt, lowRatingMax, lowRatingMinCount
	switch {
	case st.HiddenAt != nil:
		res.Visibility.Status = "hidden"
	case st.RatingCount > 0 && st.Rating < lowRatingMax:
		res.Visibility.Status = "at_risk"
	default:
		res.Visibility.Status = "safe"
	}
	inRange := db.Table("checkins").Where("checkins.store_id = ? AND checkins.created_at >= ? AND checkins.created_at < ?", st.StoreID, start, end)
	var groups []struct {
		Day    string
		Method string
		Count  int
	}
	// created_at lưu giờ địa phương. Lấy phần ngày nguyên gốc cả trên MySQL và SQLite.
	err := inRange.Session(&gorm.Session{}).Select("SUBSTR(checkins.created_at, 1, 10) AS day, method, COUNT(*) AS count").Group("SUBSTR(checkins.created_at, 1, 10), method").Scan(&groups).Error
	if err != nil {
		return nil, err
	}
	counts := make(map[string]int, days)
	res.Checkins.ByMethod = map[string]int{"qr": 0, "scan": 0}
	for _, g := range groups {
		counts[g.Day] += g.Count
		res.Checkins.Total += g.Count
		res.Checkins.ByMethod[g.Method] += g.Count
	}
	for day := start; day.Before(end); day = day.AddDate(0, 0, 1) {
		date := day.Format(time.DateOnly)
		res.Checkins.Daily = append(res.Checkins.Daily, dailyCheckins{date, counts[date]})
	}
	// Như GET /checkins: ưu tiên món đã xác nhận, sau đó mới dùng kết quả hạng 1.
	if lang == food.LangAll {
		lang = food.LangVI
	}
	err = inRange.Select("foods.food_id, foods.label, COALESCE(tr.name, vi.name, foods.name) AS name, COUNT(*) AS count").
		Joins("JOIN scans ON scans.scan_id = checkins.scan_id").
		Joins("LEFT JOIN scan_results sr ON sr.scan_id = scans.scan_id AND sr.`rank` = 1").
		Joins("JOIN foods ON foods.food_id = COALESCE(scans.confirmed_food_id, sr.food_id)").
		Joins("LEFT JOIN food_translations tr ON tr.food_id = foods.food_id AND tr.lang = ?", lang).
		Joins("LEFT JOIN food_translations vi ON vi.food_id = foods.food_id AND vi.lang = 'vi'").
		Group("foods.food_id, foods.label, foods.name, tr.name, vi.name").Order("count DESC, foods.food_id ASC").Limit(5).Scan(&res.TopFoods).Error
	return res, err
}
