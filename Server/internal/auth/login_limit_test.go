package auth

import (
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"golang.org/x/crypto/bcrypt"

	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

// Sai 5 lần / 15 phút theo (IP + email): lần 6 bị 429 kể cả nhập đúng; IP khác không bị ảnh hưởng; qua 15 phút vào được.
func TestLoginLockout(t *testing.T) {
	svc, db := newTestService(t)
	hash, _ := bcrypt.GenerateFromPassword([]byte("dung-mat-khau"), bcrypt.MinCost)
	h := string(hash)
	if err := db.Create(&user.User{UserName: "an", Email: "an@x.vn", PasswordHash: &h}).Error; err != nil {
		t.Fatal(err)
	}
	handler := NewHandler(svc, "", "", false)
	now := time.Now()
	handler.logins.now = func() time.Time { return now }
	gin.SetMode(gin.TestMode)
	r := gin.New()
	r.POST("/login", handler.Login)
	login := func(ip, email, password string, want int) {
		t.Helper()
		req := httptest.NewRequest("POST", "/login", strings.NewReader(`{"email":"`+email+`","password":"`+password+`"}`))
		req.Header.Set("Content-Type", "application/json")
		req.RemoteAddr = ip + ":5000"
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		if w.Code != want {
			t.Fatalf("%s %s: muon %d, nhan %d %s", ip, password, want, w.Code, w.Body)
		}
	}

	for i := 0; i < loginMaxFails; i++ {
		login("10.0.0.1", "an@x.vn", "sai", 401)
	}
	login("10.0.0.1", "AN@x.vn", "sai", 429)           // lần 6, email viết hoa vẫn cùng khoá
	login("10.0.0.1", "an@x.vn", "dung-mat-khau", 429) // đang bị chặn thì nhập đúng cũng không vào
	login("10.0.0.2", "an@x.vn", "dung-mat-khau", 200) // IP khác không bị chặn
	now = now.Add(loginWindow + time.Second)
	login("10.0.0.1", "an@x.vn", "dung-mat-khau", 200)
	login("10.0.0.1", "an@x.vn", "sai", 401) // đăng nhập đúng đã xoá đếm
}
