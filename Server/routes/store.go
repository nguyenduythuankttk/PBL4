package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func registerStore(api, admin *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader, reviews *review.Repository) {
	h := store.NewHandler(store.NewService(store.NewRepository(db)), images)

	pub := api.Group("/stores")
	{
		pub.GET("", h.ListStores)
		// quán gần (ghim Home, check-in khi quét món): cần đăng nhập như lúc còn ở routes/checkin.go
		pub.GET("/nearby", middleware.RequireAuth(cfg), requireActiveUser(db), h.Nearby)
		pub.GET("/:id", h.GetStore)
		pub.GET("/:id/images", h.ListImages)
	}

	stores := admin.Group("/stores")
	{
		stores.POST("", h.CreateStore)
		stores.PATCH("/:id", h.UpdateStore)
		stores.DELETE("/:id", deleteReviews(reviews), h.DeleteStore)
		stores.POST("/:id/images", h.AddImages)
		stores.DELETE("/:id/images/:image_id", h.DeleteImage)
		stores.GET("/:id/qr-token", h.QRToken)
		stores.POST("/:id/qr-token", h.QRToken)
	}

	// đề nghị quán: user gửi, admin duyệt thành quán thật hoặc từ chối
	api.POST("/store-suggestions", middleware.RequireAuth(cfg), requireActiveUser(db), h.SuggestStore)
	suggestions := admin.Group("/store-suggestions")
	{
		suggestions.GET("", h.ListSuggestions)
		suggestions.POST("/:id/approve", h.ApproveSuggestion)
		suggestions.DELETE("/:id", h.RejectSuggestion)
	}
}
