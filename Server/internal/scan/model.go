package scan

import (
	"time"

	"github.com/google/uuid"
)

type SourceType string

const (
	ESP32  SourceType = "ESP32"
	UPLOAD SourceType = "Upload"
	PHONE  SourceType = "Phone" // phiên quét bằng camera điện thoại (POST /scan-sessions)
)

type Scan struct {
	ScanID uint `gorm:"primaryKey"`
	// người sở hữu scan: user upload từ app, hoặc chủ thiết bị nếu ảnh chụp từ ESP32
	UserID uuid.UUID `gorm:"type:char(36);not null;index"`
	// thiết bị đã chụp (nil nếu upload từ app). Thành viên của thiết bị xem được scan này.
	DeviceID        *uint      `gorm:"index"`
	ImageURL        string     `gorm:"type:varchar(512);not null" validate:"required,url"`
	Source          SourceType `gorm:"type:varchar(50);not null" validate:"required,oneof=ESP32 Upload Phone"`
	Latitude        *float64   `validate:"omitempty,latitude"`
	Longitude       *float64   `validate:"omitempty,longitude"`
	ConfirmedFoodID *uint      `gorm:"index"`
	ConfirmedAt     *time.Time
	CreatedAt       time.Time
	ScanResults     []ScanResult `gorm:"foreignKey:ScanID;references:ScanID;constraint:OnDelete:CASCADE"`
	// Số khung liên tiếp AI service đã thấy cùng 1 món trước khi chốt (luồng stream, POST /devices/recognitions).
	// NULL = ảnh chụp 1 lần (app upload, nút chụp ESP32): Go tự gọi AI, không có bước chốt nhiều khung.
	FramesConfirmed *uint
	// Lúc bấm "Quét" (máy quét: POST /devices/scan-start; điện thoại: mở phiên quét). Thống kê thời gian từ bấm tới
	// lúc chốt món (N9). NULL = ảnh chụp 1 lần, hoặc scan lưu trước khi có cột này.
	StartedAt    *time.Time
	Threshold    *float64
	ModelVersion *int
}

// EffectiveThreshold dùng ngưỡng dự phòng khi AI chưa cung cấp ngưỡng cho scan.
func EffectiveThreshold(stored *float64, fallback float64) float64 {
	if stored != nil {
		return *stored
	}
	return fallback
}

type ScanResult struct {
	ScanID     uint    `gorm:"primaryKey"`
	Rank       uint    `gorm:"primaryKey"`
	FoodID     uint    `gorm:"not null;index"`
	Confidence float64 `gorm:"not null" validate:"min=0,max=1"`
}
