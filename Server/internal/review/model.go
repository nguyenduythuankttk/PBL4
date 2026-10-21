package review

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
)

type ReviewStore struct {
	ReviewID  uint             `gorm:"primaryKey"`
	StoreID   uint             `gorm:"not null;uniqueIndex:idx_review_store_user"`
	UserID    uuid.UUID        `gorm:"type:char(36);not null;uniqueIndex:idx_review_store_user"`
	Score     int              `gorm:"not null" validate:"required,min=1,max=5"`
	Comment   *string          `gorm:"type:text" validate:"omitempty,max=1000"`
	Images    jsonlist.Strings `gorm:"type:text"`
	CreatedAt time.Time
	UpdatedAt time.Time
	Store     store.Store `gorm:"belongsTo:Store;foreignKey:StoreID;references:StoreID;constraint:OnDelete:CASCADE"`
	User      user.User   `gorm:"belongsTo:User;foreignKey:UserID;references:UserID;constraint:OnDelete:CASCADE"`
}
type ReviewFood struct {
	ReviewID  uint             `gorm:"primaryKey"`
	FoodID    uint             `gorm:"not null;uniqueIndex:idx_review_food_user"`
	UserID    uuid.UUID        `gorm:"type:char(36);not null;uniqueIndex:idx_review_food_user"`
	Score     int              `gorm:"not null" validate:"required,min=1,max=5"`
	Comment   *string          `gorm:"type:text" validate:"omitempty,max=1000"`
	Images    jsonlist.Strings `gorm:"type:text"`
	CreatedAt time.Time
	UpdatedAt time.Time
	Food      food.Food `gorm:"belongsTo:Food;foreignKey:FoodID;references:FoodID;constraint:OnDelete:CASCADE"`
	User      user.User `gorm:"belongsTo:User;foreignKey:UserID;references:UserID;constraint:OnDelete:CASCADE"`
}
