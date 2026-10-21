package history

import "time"

type CreateRequest struct {
	Keyword string `json:"keyword" binding:"required,max=255"`
}

type UpdateRequest struct {
	Keyword string `json:"keyword" binding:"required,max=255"`
}

type ListQuery struct {
	Page int    `form:"page,default=1" binding:"min=1,max=1000000"`
	Size int    `form:"size,default=20" binding:"min=1,max=30"`
	Q    string `form:"q" binding:"max=255"`
}

type Response struct {
	HistoryID uint      `json:"history_id"`
	Keyword   string    `json:"keyword"`
	CreatedAt time.Time `json:"created_at"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
