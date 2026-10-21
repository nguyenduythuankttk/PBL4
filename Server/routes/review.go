package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"gorm.io/gorm"
)

func registerReview(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader) {
	for _, target := range []struct {
		path string
		kind review.Target
	}{
		{"/stores/:id/reviews", review.StoreTarget},
		{"/foods/:id/reviews", review.FoodTarget},
	} {
		h := review.NewHandler(review.NewService(review.NewRepository(db, target.kind)), images)
		group := api.Group(target.path)
		group.GET("", h.List)
		group.GET("/:review_id", h.Get)
		auth := group.Group("", middleware.RequireAuth(cfg), requireActiveUser(db))
		auth.POST("", h.Create)
		auth.PATCH("/:review_id", h.Update)
		auth.DELETE("/:review_id", h.Delete)
	}
}
