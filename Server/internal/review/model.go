package review

import (
	"time"

	"github.com/google/uuid"
)

type ReviewStore struct {
	ReviewID  uint      `gorm:"primaryKey"`
	StoreID   uint      `gorm:"not null;uniqueIndex:idx_review_store_user"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;uniqueIndex:idx_review_store_user"`
	Score     int       `gorm:"not null" validate:"required,min=1,max=5"`
	Comment   *string   `gorm:"type:text" validate:"omitempty,max=1000"`
	CreatedAt time.Time
	UpdatedAt time.Time
}
type ReviewFood struct {
	ReviewID  uint      `gorm:"primaryKey"`
	FoodID    uint      `gorm:"not null;uniqueIndex:idx_review_food_user"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;uniqueIndex:idx_review_food_user"`
	Score     int       `gorm:"not null" validate:"required,min=1,max=5"`
	Comment   *string   `gorm:"type:text" validate:"omitempty,max=1000"`
	CreatedAt time.Time
	UpdatedAt time.Time
}
