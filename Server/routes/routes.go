package routes

import (
	"context"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// mdb (MongoDB): đánh giá món/quán và bài đăng; còn lại ở MySQL (db)
func Register(r *gin.Engine, db *gorm.DB, mdb *mongo.Database, cfg *config.Config) {
	// kiểm tra thật MySQL + MongoDB (thiếu 1 trong 2 là API không dùng được), web admin hiện đèn theo kết quả này
	r.GET("/health", func(c *gin.Context) {
		ctx, cancel := context.WithTimeout(c.Request.Context(), 2*time.Second)
		defer cancel()
		res, code := gin.H{"status": "ok", "mysql": "ok", "mongodb": "ok"}, http.StatusOK
		if sqlDB, err := db.DB(); err != nil || sqlDB.PingContext(ctx) != nil {
			res["mysql"], code = "down", http.StatusServiceUnavailable
		}
		if mdb.Client().Ping(ctx, nil) != nil {
			res["mongodb"], code = "down", http.StatusServiceUnavailable
		}
		if code != http.StatusOK {
			res["status"], res["error"] = "degraded", "database unavailable"
		}
		c.JSON(code, res)
	})
	api := r.Group("/api/v1")
	// requireActiveUser đặt role theo DB: tài khoản đã xoá / bị hạ quyền không dùng tiếp token cũ (còn hạn tới 15 phút)
	admin := api.Group("/admin", middleware.RequireAuth(cfg), requireActiveUser(db), middleware.RequireRole("admin"))

	images := newUploader(r, cfg) // nil khi chưa cấu hình R2 hoặc UPLOAD_DIR
	storeReviews := review.NewRepository(db, mdb, review.StoreTarget)
	foodReviews := review.NewRepository(db, mdb, review.FoodTarget)

	registerAuth(api, db, cfg)
	registerUser(api, db, cfg, images)
	registerFood(api, admin, db, images, foodReviews)
	registerStore(api, admin, db, cfg, images, storeReviews)
	registerMenu(api, admin, db)
	registerReview(api, db, cfg, images, storeReviews, foodReviews)
	registerPost(api, db, mdb, cfg, images)
	registerFavorite(api, db, cfg)
	registerHistory(api, db, cfg)
	registerUpload(api, db, cfg, images)
	registerDevice(api, admin, db, cfg)
	registerScan(api, admin, db, cfg, images)
}
