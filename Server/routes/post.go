package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"
)

func registerPost(api *gin.RouterGroup, db *gorm.DB, mdb *mongo.Database, cfg *config.Config, images *upload.Uploader) {
	h := post.NewHandler(post.NewService(post.NewRepository(db, mdb)), images)
	posts := api.Group("/posts")
	// khách xem được; gửi token thì có thêm my_reaction (của bài và của từng bình luận)
	viewer := posts.Group("", middleware.OptionalAuth(cfg))
	viewer.GET("", h.List)
	viewer.GET("/:post_id", h.Get)
	viewer.GET("/:post_id/comments", h.Comments)

	auth := posts.Group("", middleware.RequireAuth(cfg), requireActiveUser(db))
	auth.POST("", h.Create)
	auth.PUT("/:post_id", h.Update)
	auth.DELETE("/:post_id", h.Delete)
	auth.PUT("/:post_id/reaction", h.React)
	auth.DELETE("/:post_id/reaction", h.Unreact)
	auth.POST("/:post_id/comments", h.AddComment)
	auth.PUT("/:post_id/comments/:comment_id", h.UpdateComment)
	auth.DELETE("/:post_id/comments/:comment_id", h.DeleteComment)
	// react + trả lời 1 lớp của bình luận: /reaction, /replies, /replies/:reply_id[/reaction]
	replies := &post.Replies{DB: db, Images: images, Parent: h.CommentParent, NotFound: post.ErrCommentNotFound}
	replies.Register(auth.Group("/:post_id/comments/:comment_id"))
}
