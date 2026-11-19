package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/stats"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
)

// thống kê lượt quét + xuất dữ liệu phản hồi cho AI (N9), chỉ admin
func registerStats(admin *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader) {
	h := stats.NewHandler(db, images, cfg.AIMinConfidence)
	admin.GET("/stats/scans", h.Scans)
	admin.GET("/feedback/export", h.Export)
}
