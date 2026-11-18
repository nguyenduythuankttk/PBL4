package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
)

func registerFood(api, admin *gin.RouterGroup, db *gorm.DB, images *upload.Uploader, reviews *review.Repository) {
	h := food.NewHandler(food.NewService(food.NewRepository(db)), images)

	api.GET("/sizes", h.ListSizes)
	api.GET("/foods", h.ListFoods)
	api.GET("/foods/:id", h.GetFood)
	api.GET("/foods/:id/images", h.ListImages)

	foods := admin.Group("/foods")
	{
		foods.POST("", h.CreateFood)
		foods.POST("/import", h.Import)
		foods.PUT("/:id/translations/:lang", h.SaveTranslation)
		foods.PUT("/:id/allergens", h.SetAllergens)
		foods.PATCH("/:id", h.UpdateFood)
		foods.DELETE("/:id", deleteReviews(reviews), h.DeleteFood)
		foods.POST("/:id/images", h.AddPicture)
		foods.DELETE("/:id/images/:image_id", h.DeleteImage)
	}
}
