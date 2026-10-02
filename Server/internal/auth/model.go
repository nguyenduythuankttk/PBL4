package auth

import (
	"time"

	"github.com/google/uuid"
)

// RefreshToken lưu HASH của refresh token đã cấp (không lưu token gốc),
// để thu hồi được khi logout và xoay vòng mỗi lần refresh.
type RefreshToken struct {
	TokenID   uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;index"`
	TokenHash string    `gorm:"type:char(64);not null;uniqueIndex"` // sha256 dạng hex
	ExpiresAt time.Time `gorm:"not null"`
	RevokedAt *time.Time
	CreatedAt time.Time
}

// OAuthAccount liên kết 1 user với tài khoản Google/Facebook.
// Một user có thể liên kết nhiều provider; cặp (provider, provider_user_id) là duy nhất.
type OAuthAccount struct {
	ID             uint      `gorm:"primaryKey"`
	UserID         uuid.UUID `gorm:"type:char(36);not null;index"`
	Provider       string    `gorm:"type:varchar(20);not null;uniqueIndex:idx_oauth_provider_uid"`
	ProviderUserID string    `gorm:"type:varchar(255);not null;uniqueIndex:idx_oauth_provider_uid"` // "sub" của Google, "id" của Facebook
	CreatedAt      time.Time
}

func (OAuthAccount) TableName() string { return "oauth_accounts" }
