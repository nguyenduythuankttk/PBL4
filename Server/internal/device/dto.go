package device

import (
	"time"

	"github.com/google/uuid"
)

const (
	RoleOwner  = "owner"
	RoleMember = "member"
	RoleAdmin  = "admin"
)

type CreateRequest struct {
	Name      string   `json:"name" binding:"required,max=100"`
	Latitude  *float64 `json:"latitude" binding:"omitempty,latitude"`
	Longitude *float64 `json:"longitude" binding:"omitempty,longitude"`
}

// Admin bắt buộc khai báo vị trí khi đăng ký ESP từ web.
type AdminCreateRequest struct {
	Name      string   `json:"name" binding:"required,max=100"`
	Latitude  *float64 `json:"latitude" binding:"required,latitude"`
	Longitude *float64 `json:"longitude" binding:"required,longitude"`
}

type UpdateRequest struct {
	Name      *string  `json:"name" binding:"omitempty,min=1,max=100"`
	Latitude  *float64 `json:"latitude" binding:"omitempty,latitude"`
	Longitude *float64 `json:"longitude" binding:"omitempty,longitude"`
}

type ListQuery struct {
	Page int    `form:"page,default=1" binding:"min=1,max=1000000"`
	Size int    `form:"size,default=10" binding:"min=1,max=30"`
	Q    string `form:"q" binding:"max=100"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}

// JoinRequest: app quét QR rồi gửi code lên (gửi nguyên nội dung QR cũng được)
type JoinRequest struct {
	Code string `json:"code" binding:"required"`
}

type Response struct {
	DeviceID   uint       `json:"device_id"`
	Name       string     `json:"name"`
	Latitude   *float64   `json:"latitude"`
	Longitude  *float64   `json:"longitude"`
	OwnerID    uuid.UUID  `json:"owner_id"`
	Role       string     `json:"role"` // owner | member; admin trong API quản trị
	LastSeenAt *time.Time `json:"last_seen_at"`
	LanIP      *string    `json:"lan_ip"` // chỉ chủ và thành viên thấy (người ngoài nhận 404)
	CreatedAt  time.Time  `json:"created_at"`
}

// HeartbeatRequest: ESP32 báo IPv4 trong mạng LAN của nó
type HeartbeatRequest struct {
	IP string `json:"ip" binding:"required"`
}

// CreatedResponse chỉ trả 1 lần lúc tạo: chủ thiết bị nạp DeviceKey vào firmware ESP32.
type CreatedResponse struct {
	Response
	DeviceKey string `json:"device_key"`
}

// ShareResponse: app của chủ thiết bị vẽ QRContent thành QR code cho người khác quét.
type ShareResponse struct {
	Code      string    `json:"code"`
	QRContent string    `json:"qr_content"`
	ExpiresAt time.Time `json:"expires_at"`
}

type MemberResponse struct {
	UserID   uuid.UUID `json:"user_id"`
	UserName string    `json:"user_name"`
	Avatar   *string   `json:"avatar"`
	JoinedAt time.Time `json:"joined_at"`
}
