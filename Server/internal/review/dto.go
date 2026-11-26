package review

import (
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
	"go.mongodb.org/mongo-driver/v2/bson"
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

// Response cũng là document lưu trong MongoDB (collection review_stores / review_foods).
// Reactions + Replies: react và trả lời 1 lớp kiểu Facebook, lưu trong document (xem post.Replies), JSON trả bản đã đếm.
// Author, ReactionSummary, ReplyItems chỉ có lúc trả về: tên + ảnh người viết tra bảng users, null khi tài khoản đã xoá.
type Response struct {
	ReviewID             bson.ObjectID     `json:"review_id" bson:"_id"`
	StoreID              uint              `json:"store_id,omitempty" bson:"store_id,omitempty"`
	FoodID               uint              `json:"food_id,omitempty" bson:"food_id,omitempty"`
	UserID               string            `json:"user_id" bson:"user_id"`
	Author               *post.Author      `json:"author" bson:"-"`
	Score                int               `json:"score" bson:"score"`
	Comment              *string           `json:"comment" bson:"comment"`
	Images               jsonlist.Strings  `json:"images" bson:"images"`
	Reactions            map[string]string `json:"-" bson:"reactions,omitempty"`
	Replies              []post.Reply      `json:"-" bson:"replies,omitempty"`
	post.ReactionSummary `bson:"-"`
	ReplyItems           []ReplyResponse `json:"replies" bson:"-"`
	CreatedAt            time.Time       `json:"created_at" bson:"created_at"`
	UpdatedAt            time.Time       `json:"updated_at" bson:"updated_at"`
}

type ReplyResponse struct {
	*post.CommentResponse
	IsStoreOwner *bool `json:"is_store_owner,omitempty"`
}

type OwnerListResponse struct {
	*ListResponse
	Summary struct {
		Average    float64 `json:"average"`
		Count      int     `json:"count"`
		Unanswered int64   `json:"unanswered"`
	} `json:"summary"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
