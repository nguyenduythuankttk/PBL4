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

	images := newUploader(r, cfg) // nil khi chưa cấu hình R2 hoặc UPLOAD_DIR

	registerAuth(api, db, cfg)
	registerUser(api, db, cfg, images)
	registerFood(api, admin, db, images)
	registerStore(api, admin, db, cfg, images)
	registerMenu(api, admin, db)
	registerReview(api, db, cfg, images)
	registerFavorite(api, db, cfg)
	registerHistory(api, db, cfg)
	registerUpload(api, cfg, images)
	registerDevice(api, admin, db, cfg)
	registerScan(api, db, cfg, images)
}
