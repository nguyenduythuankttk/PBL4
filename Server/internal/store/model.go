package store

import (
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
)

type Store struct {
	StoreID     uint        `gorm:"primaryKey"`
	PlaceID     *string     `gorm:"type:varchar(255);uniqueIndex"`
	Name        string      `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Address     string      `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Phone       *string     `gorm:"type:varchar(20)" validate:"omitempty,max=20"`
	ImageURL    *string     `gorm:"type:varchar(512)" validate:"omitempty,url"`
	Latitude    float64     `gorm:"not null;index:idx_store_location" validate:"latitude"`
	Longitude   float64     `gorm:"not null;index:idx_store_location" validate:"longitude"`
	OpenTime    clock.Clock `gorm:"type:smallint;not null" validate:"min=0,max=1440"`
	CloseTime   clock.Clock `gorm:"type:smallint;not null" validate:"min=0,max=1440"`
	Rating      float64     `gorm:"type:decimal(3,2);not null;default:0"`
	RatingCount int         `gorm:"not null;default:0"`
	CreatedAt   time.Time
	UpdatedAt   time.Time
}
