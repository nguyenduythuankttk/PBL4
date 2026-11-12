package routes

import (
	"bytes"
	"encoding/json"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// Sửa hồ sơ sang SĐT đã thuộc tài khoản khác (kể cả tài khoản đã xoá vẫn giữ unique index)
// phải trả 409 kèm đúng chuỗi lỗi app đang dịch, không phải 500.
// Email không đổi được (400): đổi tự do thì chiếm được tài khoản Google của người khác (xem ErrEmailLocked).
func TestUpdateMeRejectsTakenEmailAndPhone(t *testing.T) {
	db, patch, me := newUserAPI(t)
	myPhone, otherPhone, gonePhone := "+84902222222", "+84901111111", "+84903333333"
	other := user.User{UserName: "other", Email: "other@x.vn", Phone: &otherPhone}
	gone := user.User{UserName: "gone", Email: "gone@x.vn", Phone: &gonePhone}
	for _, u := range []*user.User{&other, &gone} {
		if err := db.Create(u).Error; err != nil {
			t.Fatal(err)
		}
	}
	if err := db.Delete(&gone).Error; err != nil { // xoá mềm
		t.Fatal(err)
	}
	if err := db.Model(me).Update("phone", myPhone).Error; err != nil {
		t.Fatal(err)
	}

	for _, tc := range []struct {
		name, body string
		code       int
		errMsg     string
	}{
		{"new email", `{"email":"victim@gmail.com"}`, 400, "email cannot be changed"},
		{"email of another account", `{"email":"other@x.vn"}`, 400, "email cannot be changed"},
		{"phone of another account", `{"phone":"+84901111111"}`, 409, "phone already in use"},
		{"phone of a deleted account", `{"phone":"+84903333333"}`, 409, "phone already in use"},
		// app luôn gửi lại email + SĐT hiện tại khi lưu hồ sơ
		{"own email and phone kept", `{"username":"me2","email":"me@x.vn","phone":"+84902222222"}`, 200, ""},
		{"own email in other case", `{"email":"ME@x.vn"}`, 200, ""},
	} {
		t.Run(tc.name, func(t *testing.T) {
			code, errMsg := patch(tc.body)
			if code != tc.code || errMsg != tc.errMsg {
				t.Fatalf("got %d %q, want %d %q", code, errMsg, tc.code, tc.errMsg)
			}
		})
	}
}

// Kiểm tra trùng xong thì tài khoản khác chen vào lấy mất SĐT trước lúc lưu (2 request cùng lúc):
// unique index chặn lại, vẫn phải là 409 chứ không phải 500.
func TestUpdateMeConflictRacingAnotherAccountIs409(t *testing.T) {
	db, patch, _ := newUserAPI(t)
	phone := "+84909999999"
	rival := user.User{UserName: "rival", Email: "rival@x.vn", Phone: &phone}
	err := db.Callback().Update().Before("gorm:update").Register("test:rival", func(tx *gorm.DB) {
		if rival.UserID == uuid.Nil {
			tx.Session(&gorm.Session{NewDB: true}).Create(&rival)
		}
	})
	if err != nil {
		t.Fatal(err)
	}
	if code, errMsg := patch(`{"phone":"+84909999999"}`); code != 409 || errMsg != "email or phone already in use" {
		t.Fatalf("got %d %q, want 409 %q", code, errMsg, "email or phone already in use")
	}
}

// Router chỉ có nhóm /users như production; patch gửi PATCH /users/me bằng token của tài khoản me
func newUserAPI(t *testing.T) (*gorm.DB, func(body string) (int, string), *user.User) {
	t.Helper()
	db := testDB(t)
	if err := db.AutoMigrate(&user.User{}); err != nil {
		t.Fatal(err)
	}
	me := &user.User{UserName: "me", Email: "me@x.vn"}
	if err := db.Create(me).Error; err != nil {
		t.Fatal(err)
	}
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test"}}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	registerUser(r.Group("/api/v1"), db, cfg, nil)
	tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: "user", RegisteredClaims: jwt.RegisteredClaims{
		Subject: me.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
	}}).SignedString([]byte("test"))
	if err != nil {
		t.Fatal(err)
	}
	patch := func(body string) (int, string) {
		req := httptest.NewRequest("PATCH", "/api/v1/users/me", bytes.NewBufferString(body))
		req.Header.Set("Authorization", "Bearer "+tok)
		req.Header.Set("Content-Type", "application/json")
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		var got struct {
			Error string `json:"error"`
		}
		_ = json.Unmarshal(w.Body.Bytes(), &got)
		return w.Code, got.Error
	}
	return db, patch, me
}
