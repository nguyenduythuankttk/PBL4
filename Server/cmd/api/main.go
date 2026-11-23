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
	"github.com/nguyenduythuankttk/PBL4/server/internal/app"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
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

	// tạo / cập nhật bảng, chép dữ liệu cũ, tạo admin (internal/app: test tích hợp dùng chung)
	if err := app.Migrate(context.Background(), db, mdb, cfg); err != nil {
		log.Fatalf("Migrate loi: %v", err)
	}

	go store.ScanWeekly(db) // ẩn quán điểm thấp, 3 giờ sáng thứ Hai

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
