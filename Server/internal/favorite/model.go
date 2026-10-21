package favorite

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

type FavoriteStore struct {
	StoreID   uint      `gorm:"primaryKey;autoIncrement:false"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey"`
	CreatedAt time.Time
	Store     store.Store `gorm:"belongsTo:Store;foreignKey:StoreID;references:StoreID;constraint:OnDelete:CASCADE"`
	User      user.User   `gorm:"belongsTo:User;foreignKey:UserID;references:UserID;constraint:OnDelete:CASCADE"`
}
type FavoriteFood struct {
	FoodID    uint      `gorm:"primaryKey;autoIncrement:false"`
	UserID    uuid.UUID `gorm:"type:char(36);primaryKey"`
	CreatedAt time.Time
	Food      food.Food `gorm:"belongsTo:Food;foreignKey:FoodID;references:FoodID;constraint:OnDelete:CASCADE"`
	User      user.User `gorm:"belongsTo:User;foreignKey:UserID;references:UserID;constraint:OnDelete:CASCADE"`
}
