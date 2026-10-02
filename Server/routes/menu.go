package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/menu"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func registerMenu(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	svc := menu.NewService(menu.NewRepository(db), store.NewRepository(db), food.NewRepository(db))
	h := menu.NewHandler(svc)

	// :id phải trùng tên với /stores/:id của module store, khác tên gin sẽ panic
	m := rg.Group("/stores/:id/menu")
	{
		m.GET("", h.List)
		m.GET("/:food_id/:size", h.Get)

		admin := m.Group("", middleware.RequireAuth(cfg), middleware.RequireRole("admin"))
		{
			admin.POST("", h.Create)
			admin.PATCH("/:food_id/:size", h.Update)
			admin.DELETE("/:food_id/:size", h.Delete)
		}
	}
}
