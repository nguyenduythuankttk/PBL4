package routes

import (
	"bytes"
	"encoding/json"
	"fmt"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// Key bị lộ (vd lỡ commit lên GitHub): chủ thiết bị hoặc admin tạo key mới, key cũ hết hiệu lực ngay.
// Thành viên giữ nguyên; lan_ip bị xoá vì có thể do người giữ key cũ báo lên.
func TestRotateDeviceKeyInvalidatesOldKey(t *testing.T) {
	db := testdb.Open(t)
	if err := db.AutoMigrate(&user.User{}, &device.Device{}, &device.DeviceMember{}); err != nil {
		t.Fatal(err)
	}
	owner := &user.User{UserName: "owner", Email: "owner@x.vn"}
	member := &user.User{UserName: "member", Email: "member@x.vn"}
	root := &user.User{UserName: "root", Email: "root@x.vn", Role: "admin"}
	for _, u := range []*user.User{owner, member, root} {
		if err := db.Create(u).Error; err != nil {
			t.Fatal(err)
		}
	}
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test"}}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	api := r.Group("/api/v1")
	// nhóm admin giống production (routes.Register): cần JWT + role admin
	registerDevice(api, api.Group("/admin", middleware.RequireAuth(cfg), middleware.RequireRole("admin")), db, cfg)

	token := func(u *user.User) map[string]string {
		tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: u.Role, RegisteredClaims: jwt.RegisteredClaims{
			Subject: u.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}).SignedString([]byte("test"))
		if err != nil {
			t.Fatal(err)
		}
		return map[string]string{"Authorization": "Bearer " + tok}
	}
	call := func(method, path, body string, headers map[string]string) (int, map[string]any) {
		t.Helper()
		req := httptest.NewRequest(method, "/api/v1"+path, bytes.NewBufferString(body))
		req.Header.Set("Content-Type", "application/json")
		for k, v := range headers {
			req.Header.Set(k, v)
		}
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		var out map[string]any
		json.Unmarshal(w.Body.Bytes(), &out)
		return w.Code, out
	}
	heartbeat := func(key string) int {
		t.Helper()
		code, _ := call("POST", "/devices/heartbeat", `{"ip":"192.168.1.20"}`, map[string]string{device.KeyHeader: key})
		return code
	}

	code, created := call("POST", "/devices", `{"name":"Cam 4"}`, token(owner))
	if code != 201 {
		t.Fatalf("create: %d %v", code, created)
	}
	id := uint(created["device_id"].(float64))
	oldKey := created["device_key"].(string)
	_, share := call("POST", fmt.Sprintf("/devices/%d/share", id), "", token(owner))
	if code, _ := call("POST", "/devices/join", `{"code":"`+share["qr_content"].(string)+`"}`, token(member)); code != 200 {
		t.Fatalf("join: %d", code)
	}
	if heartbeat(oldKey) != 204 {
		t.Fatal("heartbeat bang key cu truoc khi doi phai thanh cong")
	}

	// thành viên không được đổi key (403), người ngoài / admin đi đường /devices thường cũng không (404)
	path := fmt.Sprintf("/devices/%d/rotate-key", id)
	if code, _ := call("POST", path, "", token(member)); code != 403 {
		t.Fatalf("thanh vien doi key: %d, want 403", code)
	}
	if code, _ := call("POST", path, "", token(root)); code != 404 {
		t.Fatalf("admin goi /devices/:id/rotate-key: %d, want 404 (admin dung /admin/devices)", code)
	}
	if code, _ := call("POST", path, "", nil); code != 401 {
		t.Fatalf("chua dang nhap: %d, want 401", code)
	}

	// chủ thiết bị đổi key
	code, rotated := call("POST", path, "", token(owner))
	newKey, _ := rotated["device_key"].(string)
	if code != 200 || len(newKey) != 48 || newKey == oldKey || rotated["lan_ip"] != nil || rotated["role"] != "owner" {
		t.Fatalf("rotate: %d %v", code, rotated)
	}
	if heartbeat(oldKey) != 401 {
		t.Fatal("key cu van dung duoc sau khi doi")
	}
	if heartbeat(newKey) != 204 {
		t.Fatal("key moi khong dung duoc")
	}
	// thành viên vẫn còn, IP mới do ESP32 báo bằng key mới hiện ra
	if code, list := call("GET", fmt.Sprintf("/devices/%d/members", id), "", token(owner)); code != 200 {
		t.Fatalf("members: %d %v", code, list)
	}
	var members int64
	db.Model(&device.DeviceMember{}).Where("device_id = ?", id).Count(&members)
	if members != 1 {
		t.Fatalf("so thanh vien sau khi doi key = %d, want 1", members)
	}

	// admin đổi key qua API quản trị; user thường gọi API quản trị bị 403; thiết bị không tồn tại 404
	adminPath := fmt.Sprintf("/admin/devices/%d/rotate-key", id)
	if code, _ := call("POST", adminPath, "", token(owner)); code != 403 {
		t.Fatalf("user thuong goi API admin: %d, want 403", code)
	}
	if code, _ := call("POST", "/admin/devices/9999/rotate-key", "", token(root)); code != 404 {
		t.Fatalf("thiet bi khong ton tai: %d, want 404", code)
	}
	code, byAdmin := call("POST", adminPath, "", token(root))
	adminKey, _ := byAdmin["device_key"].(string)
	if code != 200 || adminKey == "" || adminKey == newKey || byAdmin["role"] != "admin" {
		t.Fatalf("admin rotate: %d %v", code, byAdmin)
	}
	if heartbeat(newKey) != 401 || heartbeat(adminKey) != 204 {
		t.Fatal("sau khi admin doi: key truoc phai het hieu luc, key admin vua tao phai dung duoc")
	}
}
