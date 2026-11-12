package routes

import (
	"context"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// Access token còn hạn (tới 15 phút) của tài khoản đã xoá không dùng tiếp được /users/me, /uploads, /admin;
// admin đã bị hạ quyền trong DB cũng hết vào /admin dù token cũ vẫn ghi role admin.
func TestDeletedOrDemotedUserTokenRejected(t *testing.T) {
	db := testDB(t)
	if err := db.AutoMigrate(&user.User{}, &device.Device{}, &device.DeviceMember{}); err != nil {
		t.Fatal(err)
	}
	gone := &user.User{UserName: "gone", Email: "gone@x.vn", Role: "admin"}
	demoted := &user.User{UserName: "demoted", Email: "demoted@x.vn", Role: "user"}
	root := &user.User{UserName: "root", Email: "root@x.vn", Role: "admin"}
	for _, u := range []*user.User{gone, demoted, root} {
		if err := db.Create(u).Error; err != nil {
			t.Fatal(err)
		}
	}
	if err := db.Delete(gone).Error; err != nil { // xoá mềm, như DELETE /users/me
		t.Fatal(err)
	}

	// các route dưới chỉ dùng MySQL: client MongoDB trỏ cổng không ai nghe, không kết nối thật
	client, err := mongo.Connect(options.Client().ApplyURI("mongodb://127.0.0.1:1"))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { client.Disconnect(context.Background()) })
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test"}, Upload: config.UploadConfig{Dir: t.TempDir(), PublicURL: "http://img"}}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	Register(r, db, client.Database("unused"), cfg)

	for _, tc := range []struct {
		who          *user.User
		method, path string
		want         int
	}{
		{gone, "GET", "/api/v1/users/me", 401},
		{gone, "POST", "/api/v1/uploads", 401},
		{gone, "GET", "/api/v1/admin/devices", 401},
		{demoted, "GET", "/api/v1/admin/devices", 403},
		{root, "GET", "/api/v1/admin/devices", 200},
	} {
		// mọi token đều ghi role admin: chỉ DB quyết định
		tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: "admin", RegisteredClaims: jwt.RegisteredClaims{
			Subject: tc.who.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}).SignedString([]byte("test"))
		if err != nil {
			t.Fatal(err)
		}
		req := httptest.NewRequest(tc.method, tc.path, nil)
		req.Header.Set("Authorization", "Bearer "+tok)
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		if w.Code != tc.want {
			t.Errorf("%s %s as %s: got %d %s, want %d", tc.method, tc.path, tc.who.UserName, w.Code, w.Body, tc.want)
		}
	}
}
