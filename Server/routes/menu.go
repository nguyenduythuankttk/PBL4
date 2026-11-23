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

func registerMenu(api, admin *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	h := menu.NewHandler(menu.NewService(menu.NewRepository(db), store.NewRepository(db), food.NewRepository(db)))

	pub := api.Group("/stores/:id/menu")
	{
		pub.GET("", h.List)
		pub.GET("/:food_id/:size", h.Get)
	}

	m := admin.Group("/stores/:id/menu")
	{
		m.POST("", h.Create)
		m.PATCH("/:food_id/:size", h.Update)
		m.DELETE("/:food_id/:size", h.Delete)
	}

	// chủ quán sửa menu quán mình: cùng handler admin, :id = quán của người gọi
	own := api.Group("/users/me/store/menu", middleware.RequireAuth(cfg), requireActiveUser(db), ownStore(db))
	{
		own.GET("", h.List)
		own.POST("", h.Create)
		own.PATCH("/:food_id/:size", h.Update)
		own.DELETE("/:food_id/:size", h.Delete)
	}
}
