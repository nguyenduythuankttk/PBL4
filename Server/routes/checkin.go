package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/checkin"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// check-in quán (HOP-DONG-API.md mục 4), đều cần đăng nhập
func registerCheckin(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	h := checkin.NewHandler(db)
	auth := []gin.HandlerFunc{middleware.RequireAuth(cfg), requireActiveUser(db)}
	api.POST("/checkins", append(auth, h.Create)...)
	api.GET("/checkins", append(auth, h.List)...)
	api.GET("/stores/nearby", append(auth, h.Nearby)...)
}
