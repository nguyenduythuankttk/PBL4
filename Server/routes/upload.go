package routes

import (
	"log"

	"github.com/gin-gonic/gin"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

func newUploader(cfg *config.Config) *upload.Uploader {
	if cfg.R2.Bucket == "" {
		log.Println("R2_BUCKET trong, tat upload anh")
		return nil
	}
	r2, err := storage.NewR2(cfg.R2)
	if err != nil {
		log.Fatalf("Khoi tao R2 loi: %v", err)
	}
	return upload.New(r2)
}

func registerUpload(api *gin.RouterGroup, cfg *config.Config, images *upload.Uploader) {
	if images == nil {
		return
	}
	api.POST("/uploads", middleware.RequireAuth(cfg), images.Upload)
}
