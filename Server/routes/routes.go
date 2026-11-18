package routes

import (
	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// mdb (MongoDB): đánh giá món/quán và bài đăng; còn lại ở MySQL (db)
func Register(r *gin.Engine, db *gorm.DB, mdb *mongo.Database, cfg *config.Config) {
	r.GET("/health", func(c *gin.Context) {
		c.JSON(200, gin.H{"status": "ok"})
	})
	api := r.Group("/api/v1")
	admin := api.Group("/admin", middleware.RequireAuth(cfg), middleware.RequireRole("admin"))

	images := newUploader(r, cfg) // nil khi chưa cấu hình R2 hoặc UPLOAD_DIR
	storeReviews := review.NewRepository(db, mdb, review.StoreTarget)
	foodReviews := review.NewRepository(db, mdb, review.FoodTarget)

	registerAuth(api, db, cfg)
	registerTranslation(api, cfg)
	registerUser(api, db, cfg, images)
	registerFood(api, admin, db, images, foodReviews)
	registerRecommend(api, db, cfg)
	registerStore(api, admin, db, cfg, images, storeReviews)
	registerMenu(api, admin, db)
	registerReview(api, db, cfg, images, storeReviews, foodReviews)
	registerPost(api, db, mdb, cfg, images)
	registerFavorite(api, db, cfg)
	registerHistory(api, db, cfg)
	registerUpload(api, cfg, images)
	registerDevice(api, admin, db, cfg)
	registerScan(api, db, cfg, images)
	registerCheckin(api, db, cfg)
}
