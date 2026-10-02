package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"gorm.io/gorm"
)
func Register(r *gin.Engine, db *gorm.DB, cfg *config.Config){
	r.GET("/health",func(c *gin.Context){
		c.JSON(200,gin.H{"status" : "ok"})
	})
	api := r.Group("/api/v1")

	registerAuth(api, db, cfg)
	registerUser(api,db,cfg)
	registerStore(api, db, cfg)
	registerFood(api, db, cfg)
	registerMenu(api, db, cfg)
}