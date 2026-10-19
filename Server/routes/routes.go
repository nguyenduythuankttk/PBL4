package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func Register(r *gin.Engine, db *gorm.DB, cfg *config.Config) {
	r.GET("/health", func(c *gin.Context) {
		c.JSON(200, gin.H{"status": "ok"})
	})
	api := r.Group("/api/v1")
	admin := api.Group("/admin", middleware.RequireAuth(cfg), middleware.RequireRole("admin"))

	registerAuth(api, db, cfg)
	registerUser(api, db, cfg)
	registerFood(api, admin, db)
	registerStore(api, admin, db)
	registerMenu(api, admin, db)
	registerUpload(api, cfg)
}
