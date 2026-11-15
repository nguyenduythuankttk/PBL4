package store

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
)

type Store struct {
	StoreID     uint        `gorm:"primaryKey"`
	PlaceID     *string     `gorm:"type:varchar(255);uniqueIndex"`
	Name        string      `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Address     string      `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Phone       *string     `gorm:"type:varchar(20)" validate:"omitempty,max=20"`
	Latitude    float64     `gorm:"not null;index:idx_store_location" validate:"latitude"`
	Longitude   float64     `gorm:"not null;index:idx_store_location" validate:"longitude"`
	OpenTime    clock.Clock `gorm:"type:smallint;not null" validate:"min=0,max=1440"`
	CloseTime   clock.Clock `gorm:"type:smallint;not null" validate:"min=0,max=1440"`
	Rating      float64     `gorm:"type:decimal(3,2);not null;default:0"`
	RatingCount int         `gorm:"not null;default:0"`
	// Mã bí mật in trong QR dán tại quán (san://store/<id>?t=<token>), dùng cho POST /checkins.
	// Không đưa vào Response công khai; admin xem/tạo lại ở /admin/stores/:id/qr-token.
	QRToken     *string     `gorm:"type:varchar(32)" json:"-"`
	CreatedAt   time.Time
	UpdatedAt   time.Time
	Images      []StoreImage `gorm:"foreignKey:StoreID;references:StoreID;constraint:OnDelete:CASCADE"`
}

type StoreImage struct {
	ImageID    uint       `gorm:"primaryKey"`
	StoreID    uint       `gorm:"not null;index"`
	UploaderID *uuid.UUID `gorm:"type:char(36);index"`
	URL        string     `gorm:"type:varchar(512);not null" validate:"required,url"`
	IsCover    bool       `gorm:"not null;default:false"`
	SortOrder  int        `gorm:"not null;default:0"`
	CreatedAt  time.Time
}
