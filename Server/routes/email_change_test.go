package routes

import (
	"bytes"
	"encoding/json"
	"log"
	"net/http/httptest"
	"os"
	"regexp"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// Đổi email phải nhập OTP gửi tới email MỚI: POST /users/me/email/otp rồi POST /users/me/email.
// Mã gắn với đúng tài khoản + đúng email, dùng 1 lần; mã xin để đăng ký không dùng được ở đây.
func TestChangeEmailRequiresOTPSentToNewEmail(t *testing.T) {
	db := testdb.Open(t)
	if err := db.AutoMigrate(&user.User{}, &auth.RefreshToken{}, &auth.OAuthAccount{}); err != nil {
		t.Fatal(err)
	}
	me := &user.User{UserName: "me", Email: "me@x.vn"} // tài khoản cũ: email chưa xác thực
	other := &user.User{UserName: "other", Email: "other@x.vn"}
	for _, u := range []*user.User{me, other} {
		if err := db.Create(u).Error; err != nil {
			t.Fatal(err)
		}
	}
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test", Access: time.Minute, Refesh: time.Hour}} // SMTP trống: mã chỉ in ra log
	gin.SetMode(gin.TestMode)
	r := gin.New()
	api := r.Group("/api/v1")
	registerAuth(api, db, cfg)
	registerUser(api, db, nil, cfg, nil)

	// chưa cấu hình SMTP thì server in mã ra log: test đọc mã ở đó, đóng vai người mở hộp thư
	var logs bytes.Buffer
	log.SetOutput(&logs)
	t.Cleanup(func() { log.SetOutput(os.Stderr) })
	otpFor := func(email string) string {
		t.Helper()
		m := regexp.MustCompile(`OTP cho `+regexp.QuoteMeta(email)+`: (\d{6})`).FindAllStringSubmatch(logs.String(), -1)
		if len(m) == 0 {
			t.Fatalf("khong thay ma OTP cho %s trong log", email)
		}
		return m[len(m)-1][1]
	}
	token := func(u *user.User) string {
		tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: "user", RegisteredClaims: jwt.RegisteredClaims{
			Subject: u.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}).SignedString([]byte("test"))
		if err != nil {
			t.Fatal(err)
		}
		return tok
	}
	call := func(u *user.User, method, path, body string) (int, map[string]any) {
		t.Helper()
		req := httptest.NewRequest(method, "/api/v1"+path, bytes.NewBufferString(body))
		req.Header.Set("Content-Type", "application/json")
		if u != nil {
			req.Header.Set("Authorization", "Bearer "+token(u))
		}
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		var out map[string]any
		json.Unmarshal(w.Body.Bytes(), &out)
		return w.Code, out
	}
	expect := func(u *user.User, method, path, body string, code int, errMsg string) map[string]any {
		t.Helper()
		got, out := call(u, method, path, body)
		msg, _ := out["error"].(string)
		if got != code || (errMsg != "" && msg != errMsg) {
			t.Fatalf("%s %s %s: %d %q, want %d %q", method, path, body, got, msg, code, errMsg)
		}
		return out
	}
	emailOf := func(u *user.User) (string, bool) {
		t.Helper()
		var got user.User
		if err := db.First(&got, "user_id = ?", u.UserID).Error; err != nil {
			t.Fatal(err)
		}
		return got.Email, got.EmailVerifiedAt != nil
	}

	// phải đăng nhập
	expect(nil, "POST", "/users/me/email/otp", `{"email":"new@x.vn"}`, 401, "")
	expect(nil, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"123456"}`, 401, "")
	// email đã thuộc tài khoản khác, email sai định dạng
	expect(me, "POST", "/users/me/email/otp", `{"email":"other@x.vn"}`, 409, "email already in use")
	expect(me, "POST", "/users/me/email/otp", `{"email":"khong-phai-email"}`, 400, "")
	// chưa xin mã mà đã đổi
	expect(me, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"123456"}`, 400, "invalid or expired otp")

	// xin mã: gửi tới email mới, xin lại ngay thì 429
	expect(me, "POST", "/users/me/email/otp", `{"email":"new@x.vn"}`, 204, "")
	code := otpFor("new@x.vn")
	expect(me, "POST", "/users/me/email/otp", `{"email":"new@x.vn"}`, 429, "otp requested too recently")

	// mã sai
	wrong := "000000"
	if wrong == code {
		wrong = "000001"
	}
	expect(me, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"`+wrong+`"}`, 400, "invalid or expired otp")
	// tài khoản khác không dùng được mã của mình
	expect(other, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"`+code+`"}`, 400, "invalid or expired otp")
	// mã của email khác không dùng được cho email này
	expect(me, "POST", "/users/me/email", `{"email":"new2@x.vn","otp":"`+code+`"}`, 400, "invalid or expired otp")
	// mã xin để ĐĂNG KÝ email new2@x.vn không dùng được để đổi email sang new2@x.vn
	expect(nil, "POST", "/auth/register/otp", `{"email":"new2@x.vn"}`, 204, "")
	expect(me, "POST", "/users/me/email", `{"email":"new2@x.vn","otp":"`+otpFor("new2@x.vn")+`"}`, 400, "invalid or expired otp")
	if email, verified := emailOf(me); email != "me@x.vn" || verified {
		t.Fatalf("truoc khi nhap dung ma: email=%q verified=%v, want me@x.vn false", email, verified)
	}

	// đúng mã: đổi email, đánh dấu đã xác thực, trả hồ sơ mới
	out := expect(me, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"`+code+`"}`, 200, "")
	if out["email"] != "new@x.vn" || out["email_verified"] != true || out["username"] != "me" {
		t.Fatalf("ho so sau khi doi: %v", out)
	}
	if email, verified := emailOf(me); email != "new@x.vn" || !verified {
		t.Fatalf("sau khi doi: email=%q verified=%v, want new@x.vn true", email, verified)
	}
	if _, out := call(me, "GET", "/users/me", ""); out["email"] != "new@x.vn" || out["email_verified"] != true {
		t.Fatalf("GET /users/me: %v", out)
	}
	// mỗi mã dùng 1 lần
	expect(me, "POST", "/users/me/email", `{"email":"new@x.vn","otp":"`+code+`"}`, 400, "invalid or expired otp")
	// email cũ được nhả ra, email mới đã có chủ
	expect(other, "POST", "/users/me/email/otp", `{"email":"new@x.vn"}`, 409, "email already in use")
	expect(other, "POST", "/users/me/email/otp", `{"email":"me@x.vn"}`, 204, "")

	// tài khoản cũ chưa xác thực: xin mã cho chính email đang dùng, nhập đúng thì thành đã xác thực
	if _, verified := emailOf(other); verified {
		t.Fatal("other phai chua xac thuc")
	}
	expect(other, "POST", "/users/me/email/otp", `{"email":"other@x.vn"}`, 204, "")
	expect(other, "POST", "/users/me/email", `{"email":"other@x.vn","otp":"`+otpFor("other@x.vn")+`"}`, 200, "")
	if email, verified := emailOf(other); email != "other@x.vn" || !verified {
		t.Fatalf("xac thuc lai email dang dung: email=%q verified=%v", email, verified)
	}
}
