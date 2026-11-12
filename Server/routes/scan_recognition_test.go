package routes

import (
	"bytes"
	"encoding/json"
	"fmt"
	"image"
	"image/jpeg"
	"math"
	"mime/multipart"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

// Luồng camera: demo_web.py chốt món trên 6 khung rồi gửi kết quả sang POST /devices/recognitions.
// Go lưu đúng con số AI gửi (không gọi AI lần 2: AI_URL trỏ vào cổng đóng, gọi là 502),
// người dùng xác nhận món đúng, web admin đọc độ chính xác từng món ở GET /admin/scans/accuracy.
func TestCameraRecognitionStoredAsIsAndAccuracy(t *testing.T) {
	db := testDB(t)
	if err := db.AutoMigrate(&user.User{}, &device.Device{}, &device.DeviceMember{}, &food.Food{}, &scan.Scan{}, &scan.ScanResult{}); err != nil {
		t.Fatal(err)
	}
	admin := &user.User{UserName: "admin", Email: "admin@x.vn", Role: "admin"}
	plain := &user.User{UserName: "plain", Email: "plain@x.vn"}
	pho := &food.Food{Name: "Phở", Label: "pho"}
	bun := &food.Food{Name: "Bún bò Huế", Label: "bun_bo_hue"}
	for _, v := range []any{admin, plain, pho, bun} {
		if err := db.Create(v).Error; err != nil {
			t.Fatal(err)
		}
	}
	local, err := storage.NewLocal(t.TempDir(), "http://localhost:8080/uploads")
	if err != nil {
		t.Fatal(err)
	}
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test"}, AIURL: "http://127.0.0.1:1", AIMinConfidence: 0.6}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	api := r.Group("/api/v1")
	adminAPI := api.Group("/admin", middleware.RequireAuth(cfg), requireActiveUser(db), middleware.RequireRole("admin"))
	registerDevice(api, adminAPI, db, cfg)
	registerScan(api, adminAPI, db, cfg, upload.New(local))

	token := func(u *user.User) string {
		tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: u.Role, RegisteredClaims: jwt.RegisteredClaims{
			Subject: u.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}).SignedString([]byte("test"))
		if err != nil {
			t.Fatal(err)
		}
		return tok
	}
	call := func(u *user.User, method, path, body string, out any) int {
		t.Helper()
		req := httptest.NewRequest(method, "/api/v1"+path, bytes.NewBufferString(body))
		req.Header.Set("Content-Type", "application/json")
		req.Header.Set("Authorization", "Bearer "+token(u))
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		if out != nil && json.Unmarshal(w.Body.Bytes(), out) != nil {
			t.Fatalf("%s %s: %d %s", method, path, w.Code, w.Body)
		}
		return w.Code
	}
	var frame bytes.Buffer
	if err := jpeg.Encode(&frame, image.NewRGBA(image.Rect(0, 0, 8, 8)), nil); err != nil {
		t.Fatal(err)
	}
	recognize := func(key, predictions string) (int, scan.Response) {
		t.Helper()
		var body bytes.Buffer
		mw := multipart.NewWriter(&body)
		fw, _ := mw.CreateFormFile("image", "frame.jpg")
		fw.Write(frame.Bytes())
		mw.WriteField("predictions", predictions)
		mw.Close()
		req := httptest.NewRequest("POST", "/api/v1/devices/recognitions", &body)
		req.Header.Set("Content-Type", mw.FormDataContentType())
		req.Header.Set("X-Device-Key", key)
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		var res scan.Response
		_ = json.Unmarshal(w.Body.Bytes(), &res)
		return w.Code, res
	}

	var created device.CreatedResponse
	if code := call(admin, "POST", "/admin/devices", `{"name":"Cam","latitude":16.05,"longitude":108.2}`, &created); code != 201 {
		t.Fatalf("create device: %d", code)
	}
	key := created.DeviceKey

	code, s1 := recognize(key, `[{"label":"pho","confidence":0.91},{"label":"bun_bo_hue","confidence":0.05}]`)
	if code != 201 || len(s1.Results) != 2 || s1.Results[0].FoodName != "Phở" || s1.Results[0].Confidence != 0.91 ||
		!s1.Recognized || s1.Threshold != 0.6 || s1.Source != scan.ESP32 || s1.DeviceID == nil {
		t.Fatalf("recognition not stored as sent: %d %+v", code, s1)
	}
	if code, _ := recognize(key, `[{"label":"banh_xeo","confidence":0.9},{"label":"pho","confidence":0.1}]`); code != 422 {
		t.Fatalf("top-1 label missing from foods must be 422 (not stored with pho on top), got %d", code)
	}
	for _, bad := range []string{`[]`, `[{"label":"pho","confidence":1.5}]`, `[{"label":"","confidence":0.9}]`, `not json`} {
		if code, _ := recognize(key, bad); code != 400 {
			t.Fatalf("predictions %s: got %d, want 400", bad, code)
		}
	}
	_, s2 := recognize(key, `[{"label":"pho","confidence":0.7}]`)

	// key lộ: tạo key mới, key cũ hết hiệu lực ngay
	var rotated device.CreatedResponse
	if code := call(admin, "POST", fmt.Sprintf("/admin/devices/%d/rotate-key", created.DeviceID), "", &rotated); code != 200 || rotated.DeviceKey == key {
		t.Fatalf("rotate key: %d %+v", code, rotated)
	}
	if code, _ := recognize(key, `[{"label":"pho","confidence":0.9}]`); code != 401 {
		t.Fatalf("old key after rotation: got %d, want 401", code)
	}
	if code, _ := recognize(rotated.DeviceKey, `[{"label":"bun_bo_hue","confidence":0.88}]`); code != 201 {
		t.Fatalf("new key: got %d, want 201", code)
	}

	// người dùng xác nhận: s1 đúng là phở, s2 AI nói phở nhưng thật ra là bún bò; scan thứ 3 chưa ai xác nhận
	for _, c := range []struct{ id, food uint }{{s1.ScanID, pho.FoodID}, {s2.ScanID, bun.FoodID}} {
		if code := call(admin, "POST", fmt.Sprintf("/scans/%d/confirm", c.id), fmt.Sprintf(`{"food_id":%d}`, c.food), nil); code != 200 {
			t.Fatalf("confirm: %d", code)
		}
	}

	var acc scan.AccuracyResponse
	if code := call(admin, "GET", "/admin/scans/accuracy", "", &acc); code != 200 {
		t.Fatalf("accuracy: %d", code)
	}
	if acc.Total != 3 || acc.Confirmed != 2 || acc.Correct != 1 || len(acc.Dishes) != 2 {
		t.Fatalf("totals: %+v", acc)
	}
	byName := map[string]scan.DishAccuracy{}
	for _, d := range acc.Dishes {
		byName[d.FoodName] = d
	}
	p, b := byName["Phở"], byName["Bún bò Huế"]
	if p.Confirmed != 1 || p.Correct != 1 || p.Predicted != 2 || math.Abs(p.AvgConfidence-0.805) > 1e-9 || p.Pending != 0 {
		t.Fatalf("pho: %+v", p)
	}
	if b.Confirmed != 1 || b.Correct != 0 || b.Predicted != 0 || b.Pending != 1 {
		t.Fatalf("bun bo hue: %+v", b)
	}
	if len(acc.Confusions) != 1 || acc.Confusions[0].TruthName != "Bún bò Huế" || acc.Confusions[0].PredName != "Phở" {
		t.Fatalf("confusions: %+v", acc.Confusions)
	}
	if call(admin, "GET", "/admin/scans/accuracy?source=Upload", "", &acc); acc.Total != 0 || len(acc.Dishes) != 0 {
		t.Fatalf("source filter: %+v", acc)
	}
	if code := call(plain, "GET", "/admin/scans/accuracy", "", nil); code != 403 {
		t.Fatalf("non-admin: got %d, want 403", code)
	}
}
