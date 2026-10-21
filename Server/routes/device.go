package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"gorm.io/gorm"
)

func registerDevice(api, admin *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	h := device.NewHandler(device.NewService(device.NewRepository(db)))

	managed := admin.Group("/devices", requireActiveUser(db))
	managed.POST("", h.AdminCreate)
	managed.GET("", h.AdminList)
	managed.PATCH("/:id", h.AdminUpdate)

	devices := api.Group("/devices", middleware.RequireAuth(cfg), requireActiveUser(db))
	devices.POST("", h.Create)
	devices.GET("", h.List)
	devices.POST("/join", h.Join)
	devices.GET("/:id", h.Get)
	devices.DELETE("/:id", h.Delete)
	devices.POST("/:id/share", h.Share)
	devices.DELETE("/:id/share", h.RevokeShare)
	devices.GET("/:id/members", h.Members)
	devices.DELETE("/:id/members/:user_id", h.RemoveMember)
}
