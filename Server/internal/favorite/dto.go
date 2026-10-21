package favorite

import "time"

type CreateRequest struct {
	StoreID *uint `json:"store_id" binding:"omitempty,min=1"`
	FoodID  *uint `json:"food_id" binding:"omitempty,min=1"`
}

type ListQuery struct {
	Page int `form:"page,default=1" binding:"min=1,max=1000000"`
	Size int `form:"size,default=20" binding:"min=1,max=30"`
}

type Response struct {
	StoreID   uint      `json:"store_id,omitempty"`
	FoodID    uint      `json:"food_id,omitempty"`
	CreatedAt time.Time `json:"created_at"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
