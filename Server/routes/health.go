package routes

import (
	"context"
	"log"
	"net/http"
	"runtime/debug"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"
)

// GET /health (giữ đường dẫn cũ, web đang gọi):
//
//	{"status":"ok","mysql":"ok","mongo":"ok","ai":"ok|down","version":"<git sha>"}
//
// MySQL hoặc MongoDB hỏng -> 503, status "down". AI hỏng vẫn 200 (app vẫn xem quán, bài đăng được), chỉ "ai": "down".
// Mỗi lần kiểm có hạn 1 giây, 3 lần kiểm chạy song song.
func health(db *gorm.DB, mdb *mongo.Database, aiURL string) gin.HandlerFunc {
	version := buildVersion()
	return func(c *gin.Context) {
		ctx, cancel := context.WithTimeout(c.Request.Context(), time.Second)
		defer cancel()
		checks := map[string]func(context.Context) error{
			"mysql": func(ctx context.Context) error {
				sqlDB, err := db.DB()
				if err != nil {
					return err
				}
				return sqlDB.PingContext(ctx)
			},
			"mongo": func(ctx context.Context) error {
				if mdb == nil {
					return mongo.ErrClientDisconnected
				}
				return mdb.Client().Ping(ctx, nil)
			},
			"ai": func(ctx context.Context) error {
				req, err := http.NewRequestWithContext(ctx, http.MethodGet, aiURL+"/health", nil)
				if err != nil {
					return err
				}
				resp, err := http.DefaultClient.Do(req)
				if err != nil {
					return err
				}
				resp.Body.Close()
				if resp.StatusCode != http.StatusOK {
					return http.ErrNotSupported
				}
				return nil
			},
		}
		out := gin.H{"status": "ok", "version": version}
		var mu sync.Mutex
		var wg sync.WaitGroup
		for name, check := range checks {
			wg.Add(1)
			go func() {
				defer wg.Done()
				state := "ok"
				if err := check(ctx); err != nil {
					log.Printf("health: %s: %v", name, err)
					state = "down"
				}
				mu.Lock()
				out[name] = state
				mu.Unlock()
			}()
		}
		wg.Wait()
		if out["mysql"] != "ok" || out["mongo"] != "ok" {
			out["status"] = "down"
			c.JSON(http.StatusServiceUnavailable, out)
			return
		}
		c.JSON(http.StatusOK, out)
	}
}

// buildVersion: commit git của bản build (go build tự gắn), thêm "-dirty" khi có sửa chưa commit.
// go run / go test không gắn thông tin git nên trả "dev".
func buildVersion() string {
	info, ok := debug.ReadBuildInfo()
	if !ok {
		return "dev"
	}
	rev, dirty := "", false
	for _, s := range info.Settings {
		switch s.Key {
		case "vcs.revision":
			rev = s.Value
		case "vcs.modified":
			dirty = s.Value == "true"
		}
	}
	if rev == "" {
		return "dev"
	}
	if len(rev) > 7 {
		rev = rev[:7]
	}
	if dirty {
		rev += "-dirty"
	}
	return rev
}
