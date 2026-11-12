package routes

import (
	"log"

	"github.com/gin-gonic/gin"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
	"gorm.io/gorm"
)

// newUploader: ưu tiên R2; không có R2 mà có UPLOAD_DIR thì lưu ảnh ra thư mục local.
// Có UPLOAD_DIR thì luôn phục vụ thư mục đó ở /uploads, để ảnh đã lưu local trước khi bật R2 vẫn mở được.
func newUploader(r *gin.Engine, cfg *config.Config) *upload.Uploader {
	if cfg.Upload.Dir != "" {
		r.Static("/uploads", cfg.Upload.Dir)
	}
	if cfg.R2.Bucket != "" {
		r2, err := storage.NewR2(cfg.R2)
		if err != nil {
			log.Fatalf("Khoi tao R2 loi: %v", err)
		}
		return upload.New(r2)
	}
	if cfg.Upload.Dir != "" {
		local, err := storage.NewLocal(cfg.Upload.Dir, cfg.Upload.PublicURL)
		if err != nil {
			log.Fatalf("Tao thu muc UPLOAD_DIR loi: %v", err)
		}
		log.Printf("R2_BUCKET trong, luu anh vao %s (%s)", cfg.Upload.Dir, cfg.Upload.PublicURL)
		return upload.New(local)
	}
	log.Println("R2_BUCKET va UPLOAD_DIR trong, tat upload anh")
	return nil
}

func registerUpload(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader) {
	if images == nil {
		return
	}
	api.POST("/uploads", middleware.RequireAuth(cfg), requireActiveUser(db), images.Upload)
}
