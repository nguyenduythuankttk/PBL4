package menu

import (
	"time"

	"github.com/shopspring/decimal"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
)

type Menu struct {
	FoodID      uint            `gorm:"primaryKey"`
	StoreID     uint            `gorm:"primaryKey"`
	Size        string          `gorm:"type:varchar(10);primaryKey" validate:"required"`
	Price       decimal.Decimal `gorm:"type:decimal(10,2);not null"`
	IsAvailable bool            `gorm:"not null"`
	CreatedAt   time.Time
	UpdatedAt   time.Time

	Store store.Store `gorm:"constraint:OnDelete:CASCADE" json:"-"`
	Food  food.Food   `gorm:"constraint:OnDelete:CASCADE" json:"-"`
	Variant food.FoodVariant `gorm:"foreignKey:FoodID,Size;references:FoodID,SizeCode;constraint:OnDelete:CASCADE" json:"-"`
}
