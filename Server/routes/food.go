package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func registerFood(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	repo := food.NewRepository(db)
	svc := food.NewService(repo)
	h := food.NewHandler(svc)

	foods := rg.Group("/foods")
	{
		// public
		foods.GET("/:id", h.GetFood)

		admin := foods.Group("", middleware.RequireAuth(cfg), middleware.RequireRole("admin"))
		{
			admin.POST("", h.CreateFood)
			admin.PATCH("/:id", h.UpdateFood)
			admin.DELETE("/:id", h.DeleteFood)
			admin.POST("/:id/images", h.AddPicture)
			admin.DELETE("/:id/images/:image_id", h.DeleteImage)
		}
	}
}
