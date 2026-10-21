package main

import (
	"log"

	"github.com/gin-gonic/gin"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/favorite"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/history"
	"github.com/nguyenduythuankttk/PBL4/server/internal/menu"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/routes"
)

func main() {
	cfg := config.Load()

	db, err := gorm.Open(mysql.Open(cfg.DB.DSN()), &gorm.Config{
		TranslateError: true,
	})
	if err != nil {
		log.Fatalf("Khong ket noi duoc DB: %v", err)
	}

	if n, err := menu.DeleteOrphans(db); err != nil {
		log.Fatalf("Don dep bang menus loi: %v", err)
	} else if n > 0 {
		log.Printf("Da xoa %d dong menu tro toi quan/mon khong con ton tai", n)
	}

	if err := db.AutoMigrate(
		&user.User{},
		&auth.RefreshToken{}, &auth.OAuthAccount{},
		&store.Store{}, &store.StoreImage{},
		&food.Food{}, &food.FoodImage{}, &food.Size{}, &food.FoodVariant{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := food.SeedSizes(db); err != nil {
		log.Fatalf("Tao bang size loi: %v", err)
	}
	if err := menu.BackfillVariants(db); err != nil {
		log.Fatalf("Them size cho menu cu loi: %v", err)
	}
	if err := db.AutoMigrate(&menu.Menu{}); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := db.AutoMigrate(
		&review.ReviewStore{}, &review.ReviewFood{},
		&favorite.FavoriteStore{}, &favorite.FavoriteFood{},
		&history.SearchHistory{},
		&store.Suggestion{},
		&device.Device{}, &device.DeviceMember{},
		&scan.Scan{}, &scan.ScanResult{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := auth.SeedAdmin(user.NewRepository(db), cfg.Admin); err != nil {
		log.Fatalf("Tao tai khoan admin loi: %v", err)
	}

	r := gin.Default()
	r.Use(middleware.CORS(cfg.AdminWebURLs))
	routes.Register(r, db, cfg)

	if err := r.Run(":" + cfg.Port); err != nil {
		log.Fatal(err)
	}
}
