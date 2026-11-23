package routes

import (
	"context"
	"log"
	"net/http"
	"strconv"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"gorm.io/gorm"
)

func registerReview(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader, storeReviews, foodReviews *review.Repository) {
	for _, target := range []struct {
		path  string
		repo  *review.Repository
		guard []gin.HandlerFunc // chạy trước khi viết / sửa đánh giá
	}{
		{"/stores/:id/reviews", storeReviews, []gin.HandlerFunc{notStoreOwner(db)}},
		{"/foods/:id/reviews", foodReviews, nil},
	} {
		h := review.NewHandler(review.NewService(target.repo), images)
		group := api.Group(target.path)
		// khách xem được; gửi token thì có thêm my_reaction của đánh giá và trả lời
		viewer := group.Group("", middleware.OptionalAuth(cfg))
		viewer.GET("", h.List)
		viewer.GET("/:review_id", h.Get)
		auth := group.Group("", middleware.RequireAuth(cfg), requireActiveUser(db))
		auth.POST("", append(target.guard, h.Create)...)
		auth.PATCH("/:review_id", append(target.guard, h.Update)...)
		auth.DELETE("/:review_id", h.Delete)
		// react + trả lời 1 lớp như bình luận bài đăng: /reaction, /replies, /replies/:reply_id[/reaction]
		replies := &post.Replies{DB: db, Images: images, Parent: h.Parent, NotFound: review.ErrReviewNotFound}
		replies.Register(auth.Group("/:review_id"))
	}
}

// deleteReviews đặt trước handler xoá quán/món: xoá thành công (204) thì xoá luôn đánh giá trong MongoDB,
// thay cho khoá ngoại ON DELETE CASCADE lúc đánh giá còn ở MySQL.
func deleteReviews(repo *review.Repository) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Next()
		if repo == nil || c.Writer.Status() != http.StatusNoContent { // nil: test dựng router không có MongoDB
			return
		}
		id, _ := strconv.ParseUint(c.Param("id"), 10, 64)
		if err := repo.DeleteTarget(context.WithoutCancel(c.Request.Context()), uint(id)); err != nil {
			log.Printf("review: xoa danh gia cua %s %d: %v", c.FullPath(), id, err)
		}
	}
}
