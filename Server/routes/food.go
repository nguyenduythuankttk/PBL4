package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
)

func registerFood(api, admin *gin.RouterGroup, db *gorm.DB) {
	h := food.NewHandler(food.NewService(food.NewRepository(db)))

	api.GET("/sizes", h.ListSizes)
	api.GET("/foods/:id", h.GetFood)
	api.GET("/foods/:id/images", h.ListImages)

	foods := admin.Group("/foods")
	{
		foods.POST("", h.CreateFood)
		foods.PATCH("/:id", h.UpdateFood)
		foods.DELETE("/:id", h.DeleteFood)
		foods.POST("/:id/images", h.AddPicture)
		foods.DELETE("/:id/images/:image_id", h.DeleteImage)
	}
}
