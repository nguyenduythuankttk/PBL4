package aiclient

import (
	"context"
	"fmt"
	"net/http"
	"net/http/httptest"
	"sync/atomic"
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

// Ngưỡng model đang chạy (phiên quét báo cho app): chưa biết thì hỏi GET /models rồi nhớ; dự đoán gửi ngưỡng thì nhớ ngưỡng
// đó; activate / lượt train Done (AI đã đổi version) thì quên, lần sau hỏi lại. AI tắt: nil (nơi gọi dùng AI_MIN_CONFIDENCE).
func TestThreshold(t *testing.T) {
	var current, models atomic.Int32
	current.Store(1)
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch r.Method + " " + r.URL.Path {
		case "GET /models":
			models.Add(1)
			fmt.Fprintf(w, `{"current":%d,"versions":[{"version":2,"threshold":0.4},{"version":1,"threshold":0.7}]}`, current.Load())
		case "POST /predict":
			fmt.Fprint(w, `{"predictions":[],"threshold":0.55,"model_version":1}`)
		case "POST /models/2/activate":
			current.Store(2)
			fmt.Fprint(w, `{"current":2}`)
		case "GET /train/5":
			fmt.Fprint(w, `{"job_id":5,"status":"Done","version":2}`)
		default:
			t.Errorf("route AI ngoài dự kiến: %s %s", r.Method, r.URL.Path)
		}
	}))
	defer ai.Close()
	c, ctx := New(ai.URL), context.Background()
	check := func(step string, want float64, calls int32) {
		t.Helper()
		got := -1.0 // nil
		if p := c.Threshold(ctx); p != nil {
			got = *p
		}
		if got != want || models.Load() != calls {
			t.Fatalf("%s: nguong %v, GET /models %d lan (muon %v, %d)", step, got, models.Load(), want, calls)
		}
	}
	check("Go vua chay", 0.7, 1)
	check("da nho", 0.7, 1)
	if _, err := c.Predict(ctx, []byte("x")); err != nil {
		t.Fatal(err)
	}
	check("sau du doan", 0.55, 1)
	if _, err := c.ActivateModel(ctx, 2); err != nil {
		t.Fatal(err)
	}
	check("sau activate", 0.4, 2)
	if _, err := c.TrainStatus(ctx, 5); err != nil {
		t.Fatal(err)
	}
	check("sau luot train Done", 0.4, 3)

	ai.Close()
	if got := New(ai.URL).Threshold(ctx); got != nil {
		t.Fatalf("AI tat: %v", *got)
	}
}
