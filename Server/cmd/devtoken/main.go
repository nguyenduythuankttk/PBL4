// Command devtoken in một JWT sống 24 giờ để thử API bằng tay (Postman, scripts/nhap_mon.py):
//
//	cd Server && go run ./cmd/devtoken        token của tài khoản admin (ADMIN_EMAIL nếu có, là superadmin; không thì admin tạo sớm nhất)
//	cd Server && go run ./cmd/devtoken user   token của tài khoản người dùng thường tạo sớm nhất
//
// Ký cho tài khoản CÓ THẬT trong DB: từ N5-H7 mọi route cần đăng nhập kiểm tài khoản còn tồn tại, token của một mã
// ngẫu nhiên bị 401 "user no longer exists". Đọc Server/.env như cmd/api.
package main

import (
	"fmt"
	"log"
	"os"
	"time"

	"github.com/golang-jwt/jwt/v5"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func main() {
	cfg := config.Load()

	role := "admin"
	if len(os.Args) > 1 {
		role = os.Args[1]
	}

	db, err := gorm.Open(mysql.Open(cfg.DB.DSN()), &gorm.Config{Logger: logger.Default.LogMode(logger.Silent)})
	if err != nil {
		log.Fatalf("Khong ket noi duoc MySQL: %v", err)
	}
	// "admin" lấy cả superadmin (tài khoản ADMIN_EMAIL); token mang role thật của tài khoản trong DB
	roles := []string{role}
	if role == "admin" {
		roles = append(roles, "superadmin")
	}
	var u user.User
	err = db.Where("role IN ? AND email = ?", roles, cfg.Admin.Email).First(&u).Error
	if err != nil {
		err = db.Where("role IN ?", roles).Order("created_at").First(&u).Error
	}
	if err != nil {
		log.Fatalf("Chua co tai khoan role %q trong DB (%v). Admin: khoi dong server 1 lan voi ADMIN_EMAIL / ADMIN_PASSWORD trong .env", role, err)
	}

	now := time.Now()
	claims := middleware.Claims{
		Role: u.Role,
		RegisteredClaims: jwt.RegisteredClaims{
			Subject:   u.UserID.String(),
			IssuedAt:  jwt.NewNumericDate(now),
			ExpiresAt: jwt.NewNumericDate(now.Add(24 * time.Hour)),
		},
	}
	token, err := jwt.NewWithClaims(jwt.SigningMethodHS256, claims).SignedString([]byte(cfg.JWT.Secert))
	if err != nil {
		log.Fatal(err)
	}
	fmt.Println(token)
}
