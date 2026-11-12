package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/favorite"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/history"
	"github.com/nguyenduythuankttk/PBL4/server/internal/menu"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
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

	// UseLocalTimeZone: trả giờ theo múi giờ máy chủ như MySQL (loc=Local), app đang hiện thẳng chuỗi giờ
	mclient, err := mongo.Connect(options.Client().ApplyURI(cfg.Mongo.URI).
		SetBSONOptions(&options.BSONOptions{UseLocalTimeZone: true}))
	if err == nil {
		ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		err = mclient.Ping(ctx, nil)
		cancel()
	}
	if err != nil {
		log.Fatalf("Khong ket noi duoc MongoDB (%s): %v", cfg.Mongo.URI, err)
	}
	mdb := mclient.Database(cfg.Mongo.DB)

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
		&favorite.FavoriteStore{}, &favorite.FavoriteFood{},
		&history.SearchHistory{},
		&store.Suggestion{},
		&device.Device{}, &device.DeviceMember{},
		&scan.Scan{}, &scan.ScanResult{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := review.Migrate(context.Background(), db, mdb); err != nil {
		log.Fatalf("Chuyen danh gia sang MongoDB loi: %v", err)
	}
	if n, err := review.Reconcile(context.Background(), db, mdb); err != nil {
		log.Printf("Don dep danh gia loi: %v", err) // không chặn server: chỉ là dọn rác + sửa điểm, lần khởi động sau chạy lại
	} else if n > 0 {
		log.Printf("Da xoa %d danh gia cua quan/mon khong con ton tai", n)
	}
	if err := post.Migrate(context.Background(), mdb); err != nil {
		log.Fatalf("Tao index bai dang loi: %v", err)
	}
	if err := auth.SeedAdmin(user.NewRepository(db), cfg.Admin); err != nil {
		log.Fatalf("Tao tai khoan admin loi: %v", err)
	}

	r := gin.Default()
	r.Use(middleware.CORS(cfg.AdminWebURLs))
	routes.Register(r, db, mdb, cfg)

	// Ctrl+C / docker stop (SIGTERM): ngừng nhận request mới, đợi request đang chạy xong (tối đa 10 giây) rồi mới thoát
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	srv := &http.Server{Addr: ":" + cfg.Port, Handler: r}
	go func() {
		if err := srv.ListenAndServe(); !errors.Is(err, http.ErrServerClosed) {
			log.Fatal(err)
		}
	}()
	log.Printf("Server chay o cong %s", cfg.Port)
	<-ctx.Done()
	stop() // bấm Ctrl+C lần nữa thì thoát ngay, không đợi
	log.Println("Dang tat server, doi request dang chay xong...")
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := srv.Shutdown(ctx); err != nil {
		log.Printf("Qua 10 giay, tat luon: %v", err)
	}
}
