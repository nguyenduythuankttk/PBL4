package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/history"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"gorm.io/gorm"
)

func registerHistory(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	h := history.NewHandler(history.NewService(history.NewRepository(db)))
	group := api.Group("/users/me/search-history", middleware.RequireAuth(cfg), requireActiveUser(db))
	group.POST("", h.Create)
	group.GET("", h.List)
	group.GET("/:id", h.Get)
	group.PATCH("/:id", h.Update)
	group.DELETE("/:id", h.Delete)
	group.DELETE("", h.Clear)
}
