package routes

import (
	"log"

	"github.com/gin-gonic/gin"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

func registerUpload(api *gin.RouterGroup, cfg *config.Config) {
	if cfg.R2.Bucket == "" {
		log.Println("R2_BUCKET trong, tat endpoint /uploads")
		return
	}
	r2, err := storage.NewR2(cfg.R2)
	if err != nil {
		log.Fatalf("Khoi tao R2 loi: %v", err)
	}
	api.POST("/uploads", middleware.RequireAuth(cfg), upload.NewHandler(r2).Upload)
}
