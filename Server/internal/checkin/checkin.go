// Package checkin: check-in quán bằng QR dán tại quán hoặc bằng lượt quét món, và tìm quán gần có bán món
// (HOP-DONG-API.md mục 4).
package checkin

import (
	"crypto/subtle"
	"errors"
	"log"
	"math"
	"net/http"
	"sort"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

const maxDistanceM = 100 // phải đứng trong bán kính này quanh quán mới check-in được

// Checkin: mỗi user chỉ có 1 dòng cho 1 quán (lần đầu). Check-in lại trả dòng cũ với first_time = false.
type Checkin struct {
	CheckinID uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;uniqueIndex:idx_checkin_user_store"`
	StoreID   uint      `gorm:"not null;uniqueIndex:idx_checkin_user_store"`
	Method    string    `gorm:"type:varchar(10);not null"` // qr | scan
	ScanID    *uint
	Latitude  float64 `gorm:"not null"` // vị trí điện thoại lúc check-in
	Longitude float64 `gorm:"not null"`
	CreatedAt time.Time
	Store     store.Store `gorm:"constraint:OnDelete:CASCADE" json:"-"` // belongs-to như bảng menus
	User      user.User   `gorm:"constraint:OnDelete:CASCADE" json:"-"`
}

type Request struct {
	StoreID   uint     `json:"store_id"  binding:"required"`
	Method    string   `json:"method"    binding:"required,oneof=qr scan"`
	QRToken   *string  `json:"qr_token"`
	ScanID    *uint    `json:"scan_id"`
	Latitude  *float64 `json:"latitude"  binding:"required,latitude"`
	Longitude *float64 `json:"longitude" binding:"required,longitude"`
}

type NearbyQuery struct {
	Latitude  *float64 `form:"latitude"  binding:"required,latitude"`
	Longitude *float64 `form:"longitude" binding:"required,longitude"`
	FoodID    uint     `form:"food_id"   binding:"required"`
	RadiusM   float64  `form:"radius_m,default=100" binding:"min=1,max=5000"`
}

type Handler struct {
	db    *gorm.DB
	scans *scan.Repository
}

func NewHandler(db *gorm.DB) *Handler {
	return &Handler{db: db, scans: scan.NewRepository(db)}
}

func fail(c *gin.Context, code int, msg string) {
	c.JSON(code, gin.H{"error": msg})
}

func internal(c *gin.Context, err error) {
	log.Printf("checkin: %v", err)
	fail(c, http.StatusInternalServerError, "internal server error")
}

// distanceM: khoảng cách 2 điểm (mét), công thức haversine (giống distanceM ở app).
func distanceM(lat1, lng1, lat2, lng2 float64) float64 {
	const r = 6371000.0
	rad := math.Pi / 180
	dLat, dLng := (lat2-lat1)*rad, (lng2-lng1)*rad
	a := math.Sin(dLat/2)*math.Sin(dLat/2) + math.Cos(lat1*rad)*math.Cos(lat2*rad)*math.Sin(dLng/2)*math.Sin(dLng/2)
	return r * 2 * math.Atan2(math.Sqrt(a), math.Sqrt(1-a))
}

func toJSON(ck *Checkin, first bool) gin.H {
	return gin.H{"checkin_id": ck.CheckinID, "store_id": ck.StoreID, "first_time": first, "created_at": ck.CreatedAt}
}

// POST /checkins (JWT)
func (h *Handler) Create(c *gin.Context) {
	userID, _ := middleware.UserID(c) // RequireAuth đứng trước
	var req Request
	if err := c.ShouldBindJSON(&req); err != nil {
		fail(c, http.StatusBadRequest, err.Error())
		return
	}
	if req.Method == "qr" && (req.QRToken == nil || *req.QRToken == "") {
		fail(c, http.StatusBadRequest, "qr_token required")
		return
	}
	if req.Method == "scan" && req.ScanID == nil {
		fail(c, http.StatusBadRequest, "scan_id required")
		return
	}
	var st store.Store
	if err := h.db.First(&st, req.StoreID).Error; errors.Is(err, gorm.ErrRecordNotFound) {
		fail(c, http.StatusNotFound, "store not found")
		return
	} else if err != nil {
		internal(c, err)
		return
	}
	switch req.Method {
	case "qr":
		if st.QRToken == nil || subtle.ConstantTimeCompare([]byte(*st.QRToken), []byte(*req.QRToken)) != 1 {
			fail(c, http.StatusBadRequest, "invalid qr token")
			return
		}
	case "scan": // lượt quét phải là của user (hoặc từ máy quét user được chia sẻ)
		if _, err := h.scans.FindVisible(*req.ScanID, userID); errors.Is(err, gorm.ErrRecordNotFound) {
			fail(c, http.StatusNotFound, "scan not found")
			return
		} else if err != nil {
			internal(c, err)
			return
		}
	}
	if distanceM(*req.Latitude, *req.Longitude, st.Latitude, st.Longitude) > maxDistanceM {
		fail(c, http.StatusForbidden, "too far from store")
		return
	}

	ck := Checkin{UserID: userID, StoreID: st.StoreID, Method: req.Method, Latitude: *req.Latitude, Longitude: *req.Longitude}
	if req.Method == "scan" {
		ck.ScanID = req.ScanID
	}
	err := h.db.Create(&ck).Error
	if err == nil {
		c.JSON(http.StatusCreated, toJSON(&ck, true))
		return
	}
	if !errors.Is(err, gorm.ErrDuplicatedKey) { // trùng (user, quán) = đã check-in từ trước
		internal(c, err)
		return
	}
	if err := h.db.Where("user_id = ? AND store_id = ?", userID, st.StoreID).First(&ck).Error; err != nil {
		internal(c, err)
		return
	}
	c.JSON(http.StatusOK, toJSON(&ck, false))
}

type listItem struct {
	StoreID   uint      `json:"store_id"`
	StoreName string    `json:"store_name"`
	Latitude  float64   `json:"latitude"`
	Longitude float64   `json:"longitude"`
	Method    string    `json:"method"`
	CreatedAt time.Time `json:"created_at"`
	ScanID    *uint     `json:"scan_id"`    // null khi check-in bằng QR
	FoodLabel *string   `json:"food_label"` // món của lượt quét: món đã xác nhận, chưa có thì món hạng 1; null khi QR
}

// GET /checkins (JWT): các quán đã check-in, cũ trước mới sau (vệt trên bản đồ). 1 truy vấn.
func (h *Handler) List(c *gin.Context) {
	userID, _ := middleware.UserID(c)
	items := []listItem{}
	err := h.db.Table("checkins").
		Select("checkins.store_id, stores.name AS store_name, stores.latitude, stores.longitude, checkins.method, checkins.created_at, "+
			"checkins.scan_id, foods.label AS food_label").
		Joins("JOIN stores ON stores.store_id = checkins.store_id").
		Joins("LEFT JOIN scans ON scans.scan_id = checkins.scan_id").
		Joins("LEFT JOIN scan_results ON scan_results.scan_id = scans.scan_id AND scan_results.`rank` = 1"). // rank là từ khoá MySQL 8
		Joins("LEFT JOIN foods ON foods.food_id = COALESCE(scans.confirmed_food_id, scan_results.food_id)").
		Where("checkins.user_id = ?", userID).Order("checkins.created_at, checkins.checkin_id").Scan(&items).Error
	if err != nil {
		internal(c, err)
		return
	}
	c.JSON(http.StatusOK, items)
}

type nearbyItem struct {
	StoreID    uint    `json:"store_id"`
	Name       string  `json:"name"`
	DistanceM  int     `json:"distance_m"`
	distExactM float64 // sắp xếp theo số chưa làm tròn
}

// GET /stores/nearby?latitude=&longitude=&food_id=&radius_m= (JWT): quán có món trong menu, trong bán kính, gần trước.
// ponytail: tính khoảng cách trong Go trên mọi quán có món này; vài nghìn quán thì lọc trước bằng khung lat/lng trong SQL.
func (h *Handler) Nearby(c *gin.Context) {
	var q NearbyQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		fail(c, http.StatusBadRequest, err.Error())
		return
	}
	var rows []struct {
		StoreID   uint
		Name      string
		Latitude  float64
		Longitude float64
	}
	err := h.db.Table("stores").Distinct("stores.store_id, stores.name, stores.latitude, stores.longitude").
		Joins("JOIN menus ON menus.store_id = stores.store_id").Where("menus.food_id = ?", q.FoodID).Scan(&rows).Error
	if err != nil {
		internal(c, err)
		return
	}
	items := []nearbyItem{}
	for _, r := range rows {
		if d := distanceM(*q.Latitude, *q.Longitude, r.Latitude, r.Longitude); d <= q.RadiusM {
			items = append(items, nearbyItem{StoreID: r.StoreID, Name: r.Name, DistanceM: int(math.Round(d)), distExactM: d})
		}
	}
	sort.Slice(items, func(i, j int) bool { return items[i].distExactM < items[j].distExactM })
	c.JSON(http.StatusOK, items)
}
