package routes

import (
	"bytes"
	"encoding/json"
	"net/http/httptest"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"gorm.io/driver/sqlite"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/history"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// Tìm lại từ khoá đã có (app gửi khi bấm Enter rồi gửi lần nữa khi mở kết quả, hoặc hôm sau tìm lại)
// không được thêm dòng trùng: bản cũ bị thay bằng bản mới ở đầu danh sách, từ khoá khác giữ nguyên.
func TestSearchHistoryKeepsOneRowPerKeyword(t *testing.T) {
	db, err := gorm.Open(sqlite.Open(filepath.Join(t.TempDir(), "test.db")), &gorm.Config{TranslateError: true})
	if err != nil {
		t.Fatal(err)
	}
	if err := db.AutoMigrate(&user.User{}, &history.SearchHistory{}); err != nil {
		t.Fatal(err)
	}
	me := &user.User{UserName: "me", Email: "me@x.vn"}
	if err := db.Create(me).Error; err != nil {
		t.Fatal(err)
	}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	registerHistory(r.Group("/api/v1"), db, &config.Config{JWT: config.JWTConfig{Secert: "test"}})
	tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: "user", RegisteredClaims: jwt.RegisteredClaims{
		Subject: me.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
	}}).SignedString([]byte("test"))
	if err != nil {
		t.Fatal(err)
	}
	call := func(method, body string) *httptest.ResponseRecorder {
		req := httptest.NewRequest(method, "/api/v1/users/me/search-history", bytes.NewBufferString(body))
		req.Header.Set("Authorization", "Bearer "+tok)
		req.Header.Set("Content-Type", "application/json")
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		return w
	}

	for _, k := range []string{"bun", "pho", " pho "} {
		if w := call("POST", `{"keyword":"`+k+`"}`); w.Code != 201 {
			t.Fatalf("POST %q: %d %s", k, w.Code, w.Body)
		}
	}
	w := call("GET", "")
	var got history.ListResponse
	if err := json.Unmarshal(w.Body.Bytes(), &got); err != nil {
		t.Fatalf("GET: %d %s", w.Code, w.Body)
	}
	var keys []string
	for _, it := range got.Items {
		keys = append(keys, it.Keyword)
	}
	if got.Total != 2 || strings.Join(keys, ",") != "pho,bun" {
		t.Fatalf("got total=%d %v, want total=2 [pho bun]", got.Total, keys)
	}
}
