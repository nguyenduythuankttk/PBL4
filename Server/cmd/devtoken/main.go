// devtoken tạo access token để test API khi chưa làm module auth.
// CHỈ dùng khi dev, không deploy.
//
//	go run ./cmd/devtoken          → token role admin
//	go run ./cmd/devtoken user     → token role user
package main

import (
	"fmt"
	"log"
	"os"
	"time"

	"github.com/golang-jwt/jwt/v5"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func main() {
	cfg := config.Load()

	role := "admin"
	if len(os.Args) > 1 {
		role = os.Args[1]
	}

	now := time.Now()
	claims := middleware.Claims{
		Role: role,
		RegisteredClaims: jwt.RegisteredClaims{
			Subject:   uuid.NewString(), // user id giả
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
