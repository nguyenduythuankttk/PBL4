package menu

import "github.com/shopspring/decimal"

type CreateRequest struct {
	FoodID      uint            `json:"food_id" binding:"required"`
	Size        string          `json:"size" binding:"required"`
	Price       decimal.Decimal `json:"price"`
	IsAvailable *bool           `json:"is_available"`
}

type UpdateRequest struct {
	Price       *decimal.Decimal `json:"price"`
	IsAvailable *bool            `json:"is_available"`
}

type Item struct {
	FoodID      uint            `json:"food_id"`
	FoodName    string          `json:"food_name"`
	Size        string          `json:"size"`
	Price       decimal.Decimal `json:"price"`
	IsAvailable bool            `json:"is_available"`
}
