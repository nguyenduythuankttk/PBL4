package main

import (
	"context"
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
	"github.com/nguyenduythuankttk/PBL4/server/internal/checkin"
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

	// bảng users đi trước và đi riêng: lần đầu thêm cột email_verified_at cần đánh dấu tài khoản đang có
	if err := user.Migrate(db); err != nil {
		log.Fatalf("Migrate bang users loi: %v", err)
	}
	if err := db.AutoMigrate(
		&auth.RefreshToken{}, &auth.OAuthAccount{},
		&store.Store{}, &store.StoreImage{},
		&food.Food{}, &food.FoodImage{}, &food.Size{}, &food.FoodVariant{},
		&food.FoodTranslation{}, &food.FoodAllergen{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := food.SeedSizes(db); err != nil {
		log.Fatalf("Tao bang size loi: %v", err)
	}
	// N2: món cũ chưa có bản vi trong food_translations thì chép từ foods.name / description (lần 2 không thêm gì)
	if err := food.BackfillVI(db); err != nil {
		log.Fatalf("Chep ban vi cua mon loi: %v", err)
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
		&checkin.Checkin{},
	); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}
	if err := review.Migrate(context.Background(), db, mdb); err != nil {
		log.Fatalf("Chuyen danh gia sang MongoDB loi: %v", err)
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

	// Tắt êm (N5-H5): Ctrl+C / SIGTERM thì ngừng nhận kết nối mới, chờ request đang chạy xong (tối đa 10 giây)
	// rồi mới đóng MySQL, MongoDB. Trước đây r.Run tắt ngang, request đang ghi DB bị cắt giữa chừng.
	srv := &http.Server{Addr: ":" + cfg.Port, Handler: r}
	stopped := make(chan error, 1)
	go func() { stopped <- srv.ListenAndServe() }()
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	select {
	case err := <-stopped: // không mở được cổng
		log.Fatal(err)
	case <-ctx.Done():
	}
	stop() // Ctrl+C lần 2 thì tắt ngay
	log.Println("Dang tat server: cho request dang chay xong (toi da 10 giay)...")
	shutdown, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := srv.Shutdown(shutdown); err != nil {
		log.Printf("Het 10 giay, con request chua xong: %v", err)
	}
	if sqlDB, err := db.DB(); err == nil {
		sqlDB.Close()
	}
	if err := mclient.Disconnect(shutdown); err != nil {
		log.Printf("Dong MongoDB loi: %v", err)
	}
	log.Println("Da tat server")
}
