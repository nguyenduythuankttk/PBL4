package main

import (
	"log"

	"github.com/gin-gonic/gin"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/menu"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/routes"
)

func main() {
	cfg := config.Load()

	db, err := gorm.Open(mysql.Open(cfg.DB.DSN()), &gorm.Config{
		TranslateError: true, // để lỗi trùng place_id thành gorm.ErrDuplicatedKey → 409
	})
	if err != nil {
		log.Fatalf("Khong ket noi duoc DB: %v", err)
	}

	if err := db.AutoMigrate(
		&user.User{},
		&auth.RefreshToken{}, &auth.OAuthAccount{},
		&store.Store{}, &store.StoreImage{},
		&food.Food{}, &food.FoodImage{},
		&menu.Menu{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}

	r := gin.Default()
	routes.Register(r, db, cfg)

	if err := r.Run(":" + cfg.Port); err != nil {
		log.Fatal(err)
	}
}