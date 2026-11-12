package routes

import (
	"bytes"
	"fmt"
	"net/http/httptest"
	"testing"

	"github.com/gin-gonic/gin"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

// Dò mật khẩu: mỗi email tối đa 5 lần/phút, mỗi máy (IP) tối đa 10 lần/phút, quá thì 429.
// Máy khác đăng nhập tài khoản khác không bị ảnh hưởng.
func TestLoginRateLimit(t *testing.T) {
	db := testDB(t)
	if err := db.AutoMigrate(&user.User{}, &auth.RefreshToken{}, &auth.OAuthAccount{}); err != nil {
		t.Fatal(err)
	}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	registerAuth(r.Group("/api/v1"), db, &config.Config{JWT: config.JWTConfig{Secert: "test"}})
	login := func(ip, email string) int {
		req := httptest.NewRequest("POST", "/api/v1/auth/login", bytes.NewBufferString(`{"email":"`+email+`","password":"123456"}`))
		req.Header.Set("Content-Type", "application/json")
		req.Header.Set("X-Forwarded-For", "9.9.9.9") // không được dùng để né giới hạn
		req.RemoteAddr = ip + ":1234"
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		return w.Code
	}
	for i := 1; i <= 5; i++ {
		if code := login("10.0.0.1", "victim@x.vn"); code != 401 {
			t.Fatalf("attempt %d: got %d, want 401", i, code)
		}
	}
	if code := login("10.0.0.2", "victim@x.vn"); code != 429 {
		t.Fatalf("6th try on the same email from another IP: got %d, want 429", code)
	}
	for i := 0; i < 4; i++ { // 10.0.0.1 đã gửi 5 lần, thêm 4 lần với email khác = 9
		if code := login("10.0.0.1", fmt.Sprintf("u%d@x.vn", i)); code != 401 {
			t.Fatalf("other email: got %d, want 401", code)
		}
	}
	if code := login("10.0.0.1", "last@x.vn"); code != 401 {
		t.Fatalf("10th request from one IP: got %d, want 401", code)
	}
	if code := login("10.0.0.1", "more@x.vn"); code != 429 {
		t.Fatalf("11th request from one IP: got %d, want 429", code)
	}
	if code := login("10.0.0.3", "someone@x.vn"); code != 401 {
		t.Fatalf("another machine: got %d, want 401", code)
	}
}
