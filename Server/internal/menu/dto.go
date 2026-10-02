package menu

import "github.com/shopspring/decimal"

// Price kiểu decimal để không sai số như float; client gửi số hay chuỗi đều được.
// Validator không đọc được decimal nên điều kiện > 0 kiểm tra ở service.
type CreateRequest struct {
	FoodID      uint            `json:"food_id" binding:"required"`
	Size        SizeEnum        `json:"size" binding:"required,oneof=S M L"`
	Price       decimal.Decimal `json:"price"`
	IsAvailable *bool           `json:"is_available"` // không gửi = true
}

type UpdateRequest struct {
	Price       *decimal.Decimal `json:"price"`
	IsAvailable *bool            `json:"is_available"`
}

// Item: 1 dòng menu kèm tên món (JOIN bảng foods). Tên field khớp alias trong SELECT.
type Item struct {
	FoodID      uint            `json:"food_id"`
	FoodName    string          `json:"food_name"`
	Size        SizeEnum        `json:"size"`
	Price       decimal.Decimal `json:"price"` // JSON là chuỗi, vd "45000"
	IsAvailable bool            `json:"is_available"`
}
