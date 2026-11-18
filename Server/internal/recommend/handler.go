package recommend

import (
	"database/sql"
	"log"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/geo"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

type Handler struct {
	db  *gorm.DB
	p   Params
	now func() time.Time
}

func NewHandler(db *gorm.DB, p Params) *Handler {
	return &Handler{db: db, p: p, now: time.Now}
}

type Query struct {
	Lat   *float64 `form:"lat" binding:"omitempty,latitude"`
	Lng   *float64 `form:"lng" binding:"omitempty,longitude"`
	Limit int      `form:"limit,default=5" binding:"min=1,max=20"`
}

type Response struct {
	FoodID  uint               `json:"food_id"`
	Lang    string             `json:"lang"`
	Weights map[string]float64 `json:"weights"`
	Items   []Item             `json:"items"`
}

// GET /foods/:id/recommend-stores?lat=&lng=&limit=5[&lang=]  (công khai)
// 3 truy vấn cho mọi số quán: món có tồn tại, điểm trung bình mọi quán (m), các quán có món trong thực đơn.
func (h *Handler) Recommend(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var q Query
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()}) // như các handler khác; N5-H9 đổi cả loạt sang httpx.BindError
		return
	}
	if (q.Lat == nil) != (q.Lng == nil) {
		c.JSON(http.StatusBadRequest, gin.H{"error": "provide both latitude (-90 to 90) and longitude (-180 to 180)"})
		return
	}
	// tên quán chưa có bản dịch: lang chỉ báo lại tiếng đã chọn (vi | en | ja) cho client
	lang := food.PickLang(c)
	if lang == food.LangAll {
		lang = food.LangVI
	}

	var n int64
	if err := h.db.Model(&food.Food{}).Where("food_id = ?", id).Count(&n).Error; err != nil {
		internal(c, err)
		return
	}
	if n == 0 {
		c.JSON(http.StatusNotFound, gin.H{"error": food.ErrFoodNotFound.Error()})
		return
	}
	var m sql.NullFloat64 // quán chưa ai chấm (rating_count = 0) không tính vào trung bình
	if err := h.db.Model(&store.Store{}).Where("rating_count > 0").Select("AVG(rating)").Scan(&m).Error; err != nil {
		internal(c, err)
		return
	}
	var cands []Candidate
	err := h.db.Table("stores").
		Select("DISTINCT stores.store_id, stores.name, stores.address, stores.latitude, stores.longitude, stores.rating, stores.rating_count, stores.open_time, stores.close_time").
		Joins("JOIN menus ON menus.store_id = stores.store_id").
		Where("menus.food_id = ? AND menus.is_available = ?", id, true).Scan(&cands).Error
	if err != nil {
		internal(c, err)
		return
	}
	hasLocation := q.Lat != nil
	for i := range cands {
		cands[i].DistanceM = -1
		if hasLocation {
			cands[i].DistanceM = geo.DistanceM(*q.Lat, *q.Lng, cands[i].Latitude, cands[i].Longitude)
		}
	}
	items := Rank(cands, m.Float64, hasLocation, h.p, h.now())
	if len(items) > q.Limit {
		items = items[:q.Limit]
	}
	weights := h.p.Weights(hasLocation)
	for k, v := range weights {
		weights[k] = round(v, 3)
	}
	c.Header("Content-Language", lang)
	c.JSON(http.StatusOK, Response{FoodID: id, Lang: lang, Weights: weights, Items: items})
}

func internal(c *gin.Context, err error) {
	log.Printf("recommend: %v", err)
	c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
}
