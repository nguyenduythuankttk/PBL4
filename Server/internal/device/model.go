package device

import (
	"time"

	"github.com/google/uuid"
)

// Device là ESP32-CAM. ESP32 không đăng nhập bằng JWT mà gửi device key trong header X-Device-Key;
// DB chỉ lưu hash của key.
type Device struct {
	DeviceID uint      `gorm:"primaryKey"`
	OwnerID  uuid.UUID `gorm:"type:char(36);not null;index"`
	Name     string    `gorm:"type:varchar(100);not null"`
	// NULL cho thiết bị cũ chưa được khai báo vị trí; (0, 0) là tọa độ hợp lệ.
	Latitude  *float64
	Longitude *float64
	KeyHash   string `gorm:"type:char(64);not null;uniqueIndex"` // sha256 dạng hex
	// mã chia sẻ nằm trong QR code; mỗi thiết bị chỉ có 1 mã còn hiệu lực
	ShareCodeHash  *string `gorm:"type:char(64);uniqueIndex"`
	ShareExpiresAt *time.Time
	LastSeenAt     *time.Time
	// IPv4 trong mạng LAN do ESP32 báo qua heartbeat; chỉ AI đọc http://<LanIP>:81/stream (demo_web.py --source),
	// app xem video qua AI và hiện IP này trong lệnh chạy AI khi chưa kết nối được
	LanIP     *string `gorm:"type:varchar(15)"`
	CreatedAt time.Time
	UpdatedAt time.Time
	Members   []DeviceMember `gorm:"foreignKey:DeviceID;references:DeviceID;constraint:OnDelete:CASCADE"`
}

// DeviceMember là user được chia sẻ thiết bị (đã quét QR). Chủ thiết bị không nằm trong bảng này.
type DeviceMember struct {
	DeviceID  uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey;index"`
	CreatedAt time.Time // lúc tham gia: chỉ xem được scan chụp từ thời điểm này
}
