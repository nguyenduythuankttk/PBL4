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

// RecognitionForm: POST /devices/recognitions, multipart/form-data, header X-Device-Key.
// demo_web.py đã chốt món trên luồng video ESP32 (6 khung liên tiếp), gửi ảnh khung lúc chốt
// và top-k đã lấy trung bình 6 khung: predictions = JSON [{"label": "pho", "confidence": 0.91}, ...]
type RecognitionForm struct {
	Image       *multipart.FileHeader `form:"image" binding:"required"`
	Predictions string                `form:"predictions" binding:"required"`
}

// AccuracyQuery: GET /admin/scans/accuracy?source=ESP32|Upload (trống = tất cả)
type AccuracyQuery struct {
	Source SourceType `form:"source" binding:"omitempty,oneof=ESP32 Upload"`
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
	// món đứng đầu đạt ngưỡng AI_MIN_CONFIDENCE; false = "không nhận diện được / không phải món ăn"
	Recognized bool    `json:"recognized"`
	Threshold  float64 `json:"threshold"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}

// DishAccuracy: 1 món, tính từ các scan người dùng đã xác nhận (POST /scans/:id/confirm).
// Độ chính xác = Correct/Confirmed; AI nói món này thì đúng Correct/Predicted lần,
// so với AvgConfidence để biết AI tự tin quá hay chưa đủ.
type DishAccuracy struct {
	FoodID        uint    `json:"food_id"`
	FoodName      string  `json:"food_name"`
	Confirmed     int64   `json:"confirmed"`      // scan người dùng xác nhận là món này
	Correct       int64   `json:"correct"`        // trong đó AI cũng đoán món này đứng đầu
	Predicted     int64   `json:"predicted"`      // scan đã xác nhận mà AI đoán món này đứng đầu
	AvgConfidence float64 `json:"avg_confidence"` // confidence trung bình của các lần đoán đó
	Pending       int64   `json:"pending"`        // AI đoán món này nhưng chưa ai xác nhận
}

// Confusion: AI đoán PredName nhưng người dùng sửa thành TruthName
type Confusion struct {
	TruthFoodID uint   `json:"truth_food_id"`
	TruthName   string `json:"truth_food_name"`
	PredFoodID  *uint  `json:"predicted_food_id"` // nil: AI không ra món nào có trong danh mục
	PredName    string `json:"predicted_food_name"`
	Count       int64  `json:"count"`
}

type AccuracyResponse struct {
	Threshold  float64        `json:"threshold"`
	Total      int64          `json:"total"`      // tổng số scan
	Confirmed  int64          `json:"confirmed"`  // scan đã có người dùng xác nhận
	Correct    int64          `json:"correct"`    // AI đoán đúng món người dùng xác nhận
	Dishes     []DishAccuracy `json:"dishes"`     // nhiều lượt xác nhận trước
	Confusions []Confusion    `json:"confusions"` // cặp nhầm nhiều nhất trước, tối đa 10
}
