package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
)

func registerStore(api, admin *gin.RouterGroup, db *gorm.DB) {
	h := store.NewHandler(store.NewService(store.NewRepository(db)))

	pub := api.Group("/stores")
	{
		pub.GET("", h.ListStores)
		pub.GET("/:id", h.GetStore)
		pub.GET("/:id/images", h.ListImages)
	}

	stores := admin.Group("/stores")
	{
		stores.POST("", h.CreateStore)
		stores.PATCH("/:id", h.UpdateStore)
		stores.DELETE("/:id", h.DeleteStore)
		stores.POST("/:id/images", h.AddImages)
		stores.DELETE("/:id/images/:image_id", h.DeleteImage)
	}
}
