package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
	"gorm.io/gorm"
)

func registerScan(api, admin *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader) {
	svc := scan.NewService(scan.NewRepository(db), food.NewRepository(db), aiclient.New(cfg.AIURL), cfg.AIMinConfidence)
	h := scan.NewHandler(svc, images)

	// app: đăng nhập bằng JWT
	scans := api.Group("/scans", middleware.RequireAuth(cfg), requireActiveUser(db))
	scans.POST("", h.Upload)
	scans.GET("", h.List)
	scans.GET("/:id", h.Get)
	scans.POST("/:id/confirm", h.Confirm)

	// camera ESP32: demo_web.py chốt món trên luồng video rồi gửi kết quả, xác thực bằng X-Device-Key của camera
	// nên nằm ngoài group /devices (group đó cần JWT)
	devices := device.NewService(device.NewRepository(db))
	api.POST("/devices/recognitions", device.RequireKey(devices), requireActiveUser(db), h.Recognize)

	admin.GET("/scans/accuracy", h.Accuracy)
}
