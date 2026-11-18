package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/recommend"
)

// gợi ý quán cho món vừa nhận diện (N8), công khai như GET /foods
func registerRecommend(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	p := recommend.Params(cfg.Recommend)
	if p == (recommend.Params{}) { // test dựng Config tay, không qua config.Load
		p = recommend.Default
	}
	api.GET("/foods/:id/recommend-stores", recommend.NewHandler(db, p).Recommend)
}
