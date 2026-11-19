package routes

import (
	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/translate"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// POST /translate: dịch máy bài / bình luận / đánh giá theo id (C6-3), cần đăng nhập
func registerTranslate(api *gin.RouterGroup, db *gorm.DB, mdb *mongo.Database, cfg *config.Config) {
	h := translate.NewHandler(mdb, cfg.TranslationGoogleKey)
	api.POST("/translate", middleware.RequireAuth(cfg), requireActiveUser(db), h.Translate)
}
