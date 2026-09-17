package favorite

import (
	"time"

	"github.com/google/uuid"
)

type FavoriteStore struct {
	StoreID   uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey"`
	CreatedAt time.Time
}
type FavoriteFood struct {
	FoodID    uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey"`
	CreatedAt time.Time
}
