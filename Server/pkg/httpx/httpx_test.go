package httpx

import (
	"encoding/json"
	"net/http/httptest"
	"regexp"
	"strings"
	"testing"

	"github.com/gin-gonic/gin"
)

// Lỗi đọc dữ liệu không lộ chữ của thư viện; lỗi luật kiểm vẫn đúng dạng web dịch được (api.js VALIDATION_RE).
func TestBindError(t *testing.T) {
	type req struct {
		Name   string   `json:"name" binding:"required"`
		Images []string `json:"images" binding:"omitempty,dive,url"`
	}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	r.POST("/", func(c *gin.Context) {
		var body req
		if err := c.ShouldBindJSON(&body); err != nil {
			BindError(c, err)
		}
	})
	send := func(body string) string {
		w := httptest.NewRecorder()
		r.ServeHTTP(w, httptest.NewRequest("POST", "/", strings.NewReader(body)))
		var out map[string]string
		json.Unmarshal(w.Body.Bytes(), &out)
		if w.Code != 400 {
			t.Fatalf("%s: muon 400, nhan %d", body, w.Code)
		}
		return out["error"]
	}
	web := regexp.MustCompile(`Key: '[^']*?\.?([A-Za-z]+)(?:\[\d+\])?' Error:Field validation for '[^']+' failed on the '([^']+)' tag`)
	got := send(`{"images":["khong-phai-url"]}`)
	if m := web.FindAllStringSubmatch(got, -1); len(m) != 2 || m[0][1] != "Name" || m[0][2] != "required" || m[1][2] != "url" || strings.Contains(got, "req.") {
		t.Fatalf("loi luat kiem: %q", got)
	}
	for _, bad := range []string{`{"name":`, `{"name":5}`, ``} {
		if got := send(bad); got != "malformed request" {
			t.Fatalf("%q: %q, muon malformed request", bad, got)
		}
	}
}
