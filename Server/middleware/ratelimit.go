package middleware

import (
	"bytes"
	"encoding/json"
	"io"
	"net/http"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
)

// RateLimit: mỗi khoá (key(c)) được tối đa n request trong mỗi khoảng window, quá thì 429.
// Khoá rỗng thì không giới hạn.
// ponytail: đếm trong RAM, chỉ đúng khi chạy 1 server; chạy nhiều server thì chuyển bộ đếm sang Redis.
func RateLimit(n int, window time.Duration, key func(*gin.Context) string) gin.HandlerFunc {
	type bucket struct {
		start time.Time
		count int
	}
	var mu sync.Mutex
	buckets := map[string]*bucket{}
	return func(c *gin.Context) {
		k := key(c)
		if k == "" {
			c.Next()
			return
		}
		now := time.Now()
		mu.Lock()
		b := buckets[k]
		if b == nil || now.Sub(b.start) >= window {
			if len(buckets) >= 10_000 { // dọn khoá đã hết hạn để map không phình mãi
				for old, v := range buckets {
					if now.Sub(v.start) >= window {
						delete(buckets, old)
					}
				}
			}
			b = &bucket{start: now}
			buckets[k] = b
		}
		b.count++
		over, wait := b.count > n, b.start.Add(window).Sub(now)
		mu.Unlock()
		if over {
			c.Header("Retry-After", strconv.Itoa(int(wait.Seconds())+1))
			c.AbortWithStatusJSON(http.StatusTooManyRequests, gin.H{"error": "too many requests"})
			return
		}
		c.Next()
	}
}

// ByIP: địa chỉ của kết nối, không đọc X-Forwarded-For (giả được để né giới hạn)
func ByIP(c *gin.Context) string { return c.RemoteIP() }

// ByEmail: email trong body JSON (đọc xong trả lại body cho handler), để không dò được mật khẩu 1 tài khoản từ nhiều máy
func ByEmail(c *gin.Context) string {
	body, _ := io.ReadAll(io.LimitReader(c.Request.Body, 64<<10))
	c.Request.Body = io.NopCloser(bytes.NewReader(body))
	var v struct {
		Email string `json:"email"`
	}
	_ = json.Unmarshal(body, &v)
	return strings.ToLower(strings.TrimSpace(v.Email))
}
