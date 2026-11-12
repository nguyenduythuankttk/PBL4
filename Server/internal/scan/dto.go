package scan

import (
	"mime/multipart"
	"time"

	"github.com/google/uuid"
)

const MaxImageSize = 5 << 20 // 5 MB

// UploadForm: POST /scans, Content-Type: multipart/form-data
type UploadForm struct {
	Image *multipart.FileHeader `form:"image" binding:"required"`
	Lat   *float64              `form:"lat"   binding:"omitempty,latitude"`
	Lng   *float64              `form:"lng"   binding:"omitempty,longitude"`
}

// DeviceQuery: POST /devices/scans?lat=&lng=  (body là ảnh JPEG thô)
type DeviceQuery struct {
	Lat *float64 `form:"lat" binding:"omitempty,latitude"`
	Lng *float64 `form:"lng" binding:"omitempty,longitude"`
}

type ListQuery struct {
	Page     int   `form:"page,default=1"  binding:"min=1"`
	Size     int   `form:"size,default=20" binding:"min=1,max=50"`
	DeviceID *uint `form:"device_id"` // chỉ lấy scan của 1 thiết bị
}

type ConfirmRequest struct {
	FoodID uint `json:"food_id" binding:"required"`
}

// CreateInput là dữ liệu handler gom lại (từ app hoặc ESP32) để đưa cho service
type CreateInput struct {
	UserID    uuid.UUID
	DeviceID  *uint
	Source    SourceType
	Image     []byte // gửi sang AI
	ImageURL  string // link R2 handler đã tải lên
	Latitude  *float64
	Longitude *float64
}

type ResultItem struct {
	Rank       uint    `json:"rank"`
	FoodID     uint    `json:"food_id"`
	FoodName   string  `json:"food_name"`
	Confidence float64 `json:"confidence"`
}

type Response struct {
	ScanID          uint         `json:"scan_id"`
	UserID          uuid.UUID    `json:"user_id"`
	DeviceID        *uint        `json:"device_id"`
	ImageURL        string       `json:"image_url"`
	Source          SourceType   `json:"source"`
	Latitude        *float64     `json:"latitude"`
	Longitude       *float64     `json:"longitude"`
	ConfirmedFoodID *uint        `json:"confirmed_food_id"`
	ConfirmedAt     *time.Time   `json:"confirmed_at"`
	CreatedAt       time.Time    `json:"created_at"`
	Results         []ResultItem `json:"results"`
	// Recognized: dự đoán cao nhất đạt ngưỡng. false = "không nhận diện được / không phải món ăn",
	// khi đó Results vẫn có top-5 để xem chi tiết nhưng app/web không được hiện như món đã nhận diện.
	Recognized bool `json:"recognized"`
	// Threshold: ngưỡng đang dùng (AI_MIN_CONFIDENCE), để app/web vẽ vạch ngưỡng mà không ghi cứng con số.
	Threshold float64 `json:"threshold"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
