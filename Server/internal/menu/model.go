package menu

import (
	"time"

	"github.com/shopspring/decimal"
)

type SizeEnum string

const (
	S SizeEnum = "S"
	M SizeEnum = "M"
	L SizeEnum = "L"
)

type Menu struct {
	FoodID      uint            `gorm:"primaryKey"`
	StoreID     uint            `gorm:"primaryKey"`
	Size        SizeEnum        `gorm:"type:varchar(10);primaryKey" validate:"required,oneof=S M L"`
	Price       decimal.Decimal `gorm:"type:decimal(10,2);not null"`
	IsAvailable bool            `gorm:"not null"` // không dùng default:true: GORM bỏ qua giá trị false khi có default, DB sẽ ghi true
	CreatedAt   time.Time
	UpdatedAt   time.Time
}
