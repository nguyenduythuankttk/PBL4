package aiclient

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"
)

// AI treo: Predict / Frame trả lỗi đúng hạn (handler đổi thành 502 "AI service unavailable").
func TestTimeouts(t *testing.T) {
	hang := make(chan struct{})
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		select {
		case <-hang:
		case <-r.Context().Done():
		}
	}))
	t.Cleanup(func() { close(hang); ai.Close() })
	c := New(ai.URL)
	c.PredictTimeout, c.FrameTimeout = 200*time.Millisecond, 100*time.Millisecond
	for name, call := range map[string]func() error{
		"predict": func() error { _, err := c.Predict(context.Background(), []byte("x")); return err },
		"frame":   func() error { _, err := c.Frame(context.Background(), 1, []byte("x")); return err },
	} {
		start := time.Now()
		if err := call(); err == nil {
			t.Fatalf("%s: AI treo ma khong loi", name)
		}
		if d := time.Since(start); d > time.Second {
			t.Fatalf("%s: cho %v, qua han", name, d)
		}
	}
}
