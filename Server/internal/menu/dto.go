package menu

import "github.com/shopspring/decimal"

type CreateRequest struct {
	FoodName string `json:"food_name" binding:"omitempty,max=255"`
	// FoodID is retained for older clients; new clients submit FoodName.
	FoodID      uint            `json:"food_id"`
	Size        string          `json:"size" binding:"required,max=10"`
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
