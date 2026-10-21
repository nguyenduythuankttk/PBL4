package review

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
)

// ImageURLs: link lấy từ POST /uploads, server từ chối link ngoài bucket R2
type CreateRequest struct {
	Score     int      `json:"score" binding:"required,min=1,max=5"`
	Comment   *string  `json:"comment" binding:"omitempty,max=1000"`
	ImageURLs []string `json:"image_urls" binding:"omitempty,max=5,dive,url"`
}

// ImageURLs khác nil thì thay toàn bộ danh sách ảnh ([] để xoá hết)
type UpdateRequest struct {
	Score     *int      `json:"score" binding:"omitempty,min=1,max=5"`
	Comment   *string   `json:"comment" binding:"omitempty,max=1000"`
	ImageURLs *[]string `json:"image_urls" binding:"omitempty,max=5,dive,url"`
}

type ListQuery struct {
	Page int `form:"page,default=1" binding:"min=1,max=1000000"`
	Size int `form:"size,default=20" binding:"min=1,max=30"`
}

type Response struct {
	ReviewID  uint             `json:"review_id"`
	StoreID   uint             `json:"store_id,omitempty"`
	FoodID    uint             `json:"food_id,omitempty"`
	UserID    uuid.UUID        `json:"user_id"`
	Score     int              `json:"score"`
	Comment   *string          `json:"comment"`
	Images    jsonlist.Strings `json:"images"`
	CreatedAt time.Time        `json:"created_at"`
	UpdatedAt time.Time        `json:"updated_at"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
