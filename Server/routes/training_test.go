package routes

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"mime/multipart"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"sync/atomic"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/training"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"
	"gorm.io/gorm"
)

type trainingFixture struct {
	router   *gin.Engine
	db       *gorm.DB
	operator user.User
	dish     food.Food
	jwt      map[string]string
}

func newTrainingFixture(t *testing.T, aiURL string) *trainingFixture {
	t.Helper()
	f := &trainingFixture{
		db:       testdb.Open(t),
		operator: user.User{UserName: "operator", Email: "operator@example.test"},
		dish:     food.Food{Name: "Tàu hũ", Label: "Tau-Hu"}, // dòng cũ lưu nguyên văn: Go vẫn gửi AI mã "tau_hu", đọc tên theo mã
		jwt:      make(map[string]string),
	}
	for range 2 {
		if err := f.db.AutoMigrate(&user.User{}, &food.Food{}, &training.TrainingJob{}); err != nil {
			t.Fatal(err)
		}
	}
	if err := f.db.Create(&f.operator).Error; err != nil {
		t.Fatal(err)
	}
	if err := f.db.Create(&f.dish).Error; err != nil {
		t.Fatal(err)
	}
	cfg := &config.Config{AIURL: aiURL, JWT: config.JWTConfig{Secert: "test"}}
	for _, role := range []string{"user", "admin"} {
		claims := middleware.Claims{Role: role, RegisteredClaims: jwt.RegisteredClaims{
			Subject: f.operator.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}
		signed, err := jwt.NewWithClaims(jwt.SigningMethodHS256, claims).SignedString([]byte(cfg.JWT.Secert))
		if err != nil {
			t.Fatal(err)
		}
		f.jwt[role] = signed
	}
	client, err := mongo.Connect(options.Client().ApplyURI("mongodb://127.0.0.1:1"))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = client.Disconnect(context.Background()) })
	gin.SetMode(gin.TestMode)
	f.router = gin.New()
	Register(f.router, f.db, client.Database("test"), cfg)
	return f
}

func (f *trainingFixture) call(role, method, path string, body io.Reader, contentType string) *httptest.ResponseRecorder {
	req := httptest.NewRequest(method, "/api/v1/admin"+path, body)
	if f.jwt[role] != "" {
		req.Header.Set("Authorization", "Bearer "+f.jwt[role])
	}
	if contentType != "" {
		req.Header.Set("Content-Type", contentType)
	}
	rec := httptest.NewRecorder()
	f.router.ServeHTTP(rec, req)
	return rec
}

func trainingJSON[T any](t *testing.T, rec *httptest.ResponseRecorder, want int) T {
	t.Helper()
	var out T
	if rec.Code != want {
		t.Fatalf("HTTP %d, muốn %d. Body: %s", rec.Code, want, rec.Body)
	}
	if err := json.Unmarshal(rec.Body.Bytes(), &out); err != nil {
		t.Fatal(err)
	}
	return out
}

func trainingError(t *testing.T, rec *httptest.ResponseRecorder, want int, message string) {
	t.Helper()
	if got := trainingJSON[map[string]string](t, rec, want)["error"]; got != message {
		t.Fatalf("lỗi %q, muốn %q", got, message)
	}
}

func TestTrainingModelsAndSamples(t *testing.T) {
	const digest = "0123456789abcdef0123456789abcdef01234567"
	var upload bytes.Buffer
	mp := multipart.NewWriter(&upload)
	for _, name := range []string{"one.jpg", "two.jpg"} {
		p, err := mp.CreateFormFile("image", name)
		if err != nil {
			t.Fatal(err)
		}
		if _, err := io.WriteString(p, name); err != nil {
			t.Fatal(err)
		}
	}
	if err := mp.Close(); err != nil {
		t.Fatal(err)
	}
	const group = "video số 1 & 2"
	jpeg := []byte{0xff, 0xd8, 0xff, 0xd9}
	var requests atomic.Int32
	var foodID atomic.Uint64
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		requests.Add(1)
		samplePath := fmt.Sprintf("/samples/%d", foodID.Load())
		switch r.Method + " " + r.URL.Path {
		case "GET /models":
			fmt.Fprintf(w, `{"current":1,"versions":[{"version":1,"source":"system","threshold":0.7,"foods":[{"food_id":%d,"label":"tau_hu","top1":0.9,"test_images":25}]}],"base_labels":["banh_beo","pho"]}`, foodID.Load())
		case "POST /models/1/activate":
			fmt.Fprint(w, `{"current":1}`)
		case "POST /models/99/activate":
			w.WriteHeader(http.StatusNotFound)
			fmt.Fprint(w, `{"error":"model version not found"}`)
		case "GET " + samplePath:
			fmt.Fprintf(w, `{"food_id":%d,"count":2,"groups":1,"min_images":100,"min_groups":5,"ready":false,"reason":"có 2 ảnh (cần ≥ 100)","samples":[]}`, foodID.Load())
		case "POST " + samplePath:
			body, err := io.ReadAll(r.Body)
			if err != nil || !bytes.Equal(body, upload.Bytes()) || r.ContentLength != int64(upload.Len()) || r.Header.Get("Content-Type") != mp.FormDataContentType() {
				t.Error("multipart tới AI khác dữ liệu đã gửi")
			}
			if q := r.URL.Query(); q.Get("label") != "tau_hu" || q.Get("group") != group {
				t.Errorf("query tới AI: %v", q)
			}
			fmt.Fprint(w, `{"added":2,"duplicate":0,"near_duplicate":0,"invalid":0,"count":2,"groups":1}`)
		case "GET " + samplePath + "/" + digest + ".jpg":
			w.Header().Set("Content-Type", "image/jpeg")
			_, _ = w.Write(jpeg)
		case "DELETE " + samplePath + "/" + digest:
			w.WriteHeader(http.StatusNoContent)
		default:
			t.Errorf("route AI ngoài dự kiến: %s %s", r.Method, r.URL.Path)
			w.WriteHeader(http.StatusNotFound)
			fmt.Fprint(w, `{"error":"not found"}`)
		}
	}))
	defer ai.Close()
	f := newTrainingFixture(t, ai.URL)
	foodID.Store(uint64(f.dish.FoodID))
	samples := fmt.Sprintf("/foods/%d/training-samples", f.dish.FoodID)
	for _, route := range []struct{ method, path string }{
		{"GET", "/models"}, {"POST", "/models/1/activate"},
		{"GET", "/training-jobs"}, {"POST", "/training-jobs"},
		{"GET", samples}, {"POST", samples}, {"GET", samples + "/" + digest + ".jpg"}, {"DELETE", samples + "/" + digest},
	} {
		trainingError(t, f.call("user", route.method, route.path, nil, ""), 403, "forbidden")
	}
	trainingError(t, f.call("", "GET", "/models", nil, ""), 401, "missing Authorization header")
	if requests.Load() != 0 {
		t.Fatal("request thiếu quyền đã tới AI")
	}

	models := trainingJSON[aiclient.TrainingModels](t, f.call("admin", "GET", "/models", nil, ""), 200)
	if models.Current != 1 || len(models.Versions) != 1 || len(models.Versions[0].Foods) != 1 ||
		models.Versions[0].Foods[0].Name != f.dish.Name || models.Versions[0].Threshold == nil || *models.Versions[0].Threshold != 0.7 {
		t.Fatalf("models: %+v", models)
	}
	// mã 30 món gốc AI trả đi nguyên tới web (trang Huấn luyện AI chỉ cho thêm ảnh món ngoài danh sách này)
	if len(models.BaseLabels) != 2 || models.BaseLabels[1] != "pho" {
		t.Fatalf("base_labels: %+v", models.BaseLabels)
	}
	if result := trainingJSON[map[string]int](t, f.call("admin", "POST", "/models/1/activate", nil, ""), 200); result["current"] != 1 {
		t.Fatalf("activate: %v", result)
	}
	trainingError(t, f.call("admin", "POST", "/models/99/activate", nil, ""), 404, "model version not found")
	// ready / reason của AI tới web nguyên vẹn (web không tự tính lại điều kiện đủ ảnh)
	if result := trainingJSON[map[string]any](t, f.call("admin", "GET", samples, nil, ""), 200); result["min_images"] != float64(100) ||
		result["ready"] != false || result["reason"] != "có 2 ảnh (cần ≥ 100)" {
		t.Fatalf("ảnh: %v", result)
	}
	if result := trainingJSON[map[string]int](t, f.call("admin", "POST", samples+"?group=video+s%E1%BB%91+1+%26+2", bytes.NewReader(upload.Bytes()), mp.FormDataContentType()), 200); result["added"] != 2 {
		t.Fatalf("upload: %v", result)
	}
	rec := f.call("admin", "GET", samples+"/"+digest+".jpg", nil, "")
	if rec.Code != 200 || rec.Header().Get("Content-Type") != "image/jpeg" || !bytes.Equal(rec.Body.Bytes(), jpeg) {
		t.Fatalf("ảnh JPEG: %d %v %v", rec.Code, rec.Header(), rec.Body.Bytes())
	}
	if rec := f.call("admin", "DELETE", samples+"/"+digest, nil, ""); rec.Code != 204 || rec.Body.Len() != 0 {
		t.Fatalf("xoá ảnh: %d %s", rec.Code, rec.Body)
	}

	before := requests.Load()
	trainingError(t, f.call("admin", "GET", "/foods/9000/training-samples", nil, ""), 404, "food not found")
	trainingError(t, f.call("admin", "GET", samples+"/"+digest, nil, ""), 404, "sample not found")
	trainingError(t, f.call("admin", "POST", samples, strings.NewReader(strings.Repeat("a", (8<<20)+1)), mp.FormDataContentType()), 413, "request too large (max 8MB)")
	if requests.Load() != before {
		t.Fatal("request không hợp lệ đã tới AI")
	}
}

func TestTrainingJobs(t *testing.T) {
	var polls atomic.Int32
	var starts atomic.Int32
	var foodID, legacyID atomic.Uint64
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost && r.URL.Path == "/train" {
			var in struct {
				JobID uint                    `json:"job_id"`
				Foods []aiclient.TrainingFood `json:"foods"`
			}
			if err := json.NewDecoder(r.Body).Decode(&in); err != nil || in.JobID == 0 || len(in.Foods) != 1 ||
				in.Foods[0] != (aiclient.TrainingFood{FoodID: uint(foodID.Load()), Label: "tau_hu", Name: "Tàu hũ nước đường"}) {
				t.Errorf("payload /train: %+v, %v", in, err)
			}
			switch starts.Add(1) {
			case 3:
				w.WriteHeader(409)
				fmt.Fprint(w, `{"error":"training already running"}`)
				return
			case 4:
				w.WriteHeader(500)
				fmt.Fprint(w, `{"error":"boom"}`)
				return
			}
			w.WriteHeader(201)
			fmt.Fprintf(w, `{"job_id":%d,"status":"Running","skipped":[]}`, in.JobID)
			return
		}
		if r.Method == http.MethodGet && r.URL.Path == "/train/1" {
			polls.Add(1)
			id := foodID.Load()
			fmt.Fprintf(w, `{"job_id":1,"status":"Done","version":2,"finished_at":"2026-11-26T11:00:00+07:00","skipped":[{"food_id":%d,"label":"tau_hu","images":10,"groups":1,"reason":"chưa đủ ảnh"}],"metrics":{"base_top1":0.91,"foods":[{"food_id":%d,"top1":0.85},{"food_id":null,"label":"tau_hu","top1":0.84},{"food_id":%d,"top1":0.5}]}}`, id, id, legacyID.Load())
			return
		}
		if r.Method == http.MethodGet && r.URL.Path == "/train/2" {
			polls.Add(1)
			w.WriteHeader(404)
			fmt.Fprint(w, `{"error":"training job not found"}`)
			return
		}
		t.Errorf("request AI ngoài dự kiến: %s %s", r.Method, r.URL.Path)
		w.WriteHeader(500)
	}))
	defer ai.Close()
	f := newTrainingFixture(t, ai.URL)
	// dòng lưu đúng mã "tau_hu" (tạo sau) thắng dòng cũ "Tau-Hu" của fixture, như scan: /train gửi món này, tên theo mã
	// cũng lấy món này; tên theo food_id vẫn đúng cho dòng cũ (version / lượt cũ có thể còn food_id đó)
	exact := food.Food{Name: "Tàu hũ nước đường", Label: "tau_hu"}
	if err := f.db.Create(&exact).Error; err != nil {
		t.Fatal(err)
	}
	foodID.Store(uint64(exact.FoodID))
	legacyID.Store(uint64(f.dish.FoodID))
	create := func() *httptest.ResponseRecorder { return f.call("admin", "POST", "/training-jobs", nil, "") }
	list := func() []training.TrainingJob {
		return trainingJSON[[]training.TrainingJob](t, f.call("admin", "GET", "/training-jobs", nil, ""), 200)
	}
	if jobs := list(); jobs == nil || len(jobs) != 0 {
		t.Fatalf("lịch sử rỗng: %+v", jobs)
	}
	var wg sync.WaitGroup
	results := make(chan *httptest.ResponseRecorder, 2)
	for range 2 {
		wg.Go(func() { results <- create() })
	}
	wg.Wait()
	close(results)
	for rec := range results {
		switch rec.Code {
		case 201:
			job := trainingJSON[training.TrainingJob](t, rec, 201)
			if job.JobID != 1 || job.Status != training.Running || job.CreatedAt.IsZero() || job.FinishedAt != nil {
				t.Fatalf("job mới: %+v", job)
			}
		case 409:
			trainingError(t, rec, 409, "training already running")
		default:
			t.Fatalf("tạo job: %d %s", rec.Code, rec.Body)
		}
	}
	if starts.Load() != 1 {
		t.Fatalf("AI nhận %d lệnh train đồng thời", starts.Load())
	}
	for range 2 {
		jobs := list()
		if len(jobs) != 1 {
			t.Fatalf("lịch sử: %+v", jobs)
		}
		job := jobs[0]
		if job.Status != training.Done || job.Version == nil || *job.Version != 2 || job.FinishedAt == nil ||
			len(job.Skipped) != 1 || job.Skipped[0].Name != exact.Name || job.Skipped[0].Reason != "chưa đủ ảnh" ||
			job.Metrics == nil || len(job.Metrics.Foods) != 3 || job.Metrics.Foods[0].Name != exact.Name ||
			job.Metrics.Foods[1].Name != exact.Name || job.Metrics.Foods[1].FoodID != nil || job.Metrics.Foods[2].Name != f.dish.Name {
			t.Fatalf("job xong: %+v", job)
		}
	}
	var saved training.TrainingJob
	if err := f.db.First(&saved, 1).Error; err != nil || saved.StartedBy != f.operator.UserID || saved.Status != training.Done || polls.Load() != 1 {
		t.Fatalf("job đã lưu: %+v, %v, số lần hỏi AI: %d", saved, err, polls.Load())
	}

	job := trainingJSON[training.TrainingJob](t, create(), 201)
	if err := f.db.Model(&training.TrainingJob{}).Where("job_id = ?", job.JobID).Update("status", training.Pending).Error; err != nil {
		t.Fatal(err)
	}
	jobs := list()
	if len(jobs) != 2 || jobs[0].JobID != job.JobID || jobs[0].Status != training.Failed ||
		jobs[0].FinishedAt == nil || jobs[0].Error == nil || *jobs[0].Error != "AI khởi động lại giữa lượt, bấm Train lại" {
		t.Fatalf("AI mất job Pending: %+v", jobs)
	}
	// AI không nhận lượt (bận / lỗi): không để lại dòng nào, lịch sử giữ nguyên 2 lượt
	trainingError(t, create(), 409, "training already running")
	trainingError(t, create(), 503, "ai service unavailable")
	if jobs = list(); len(jobs) != 2 || jobs[0].JobID != job.JobID || starts.Load() != 4 {
		t.Fatalf("AI từ chối train: %+v", jobs)
	}
}

func TestTrainingAIUnavailable(t *testing.T) {
	ai := httptest.NewServer(http.NotFoundHandler())
	ai.Close()
	f := newTrainingFixture(t, ai.URL)
	trainingError(t, f.call("admin", "GET", "/models", nil, ""), 503, "ai service unavailable")
	// bấm Train lại khi AI tắt: 503, không tạo dòng "Không đạt — ai service unavailable" nào
	for range 2 {
		trainingError(t, f.call("admin", "POST", "/training-jobs", nil, ""), 503, "ai service unavailable")
	}
	var rows int64
	if err := f.db.Model(&training.TrainingJob{}).Count(&rows).Error; err != nil || rows != 0 {
		t.Fatalf("job khi AI tắt: %d dòng, %v", rows, err)
	}
	if jobs := trainingJSON[[]training.TrainingJob](t, f.call("admin", "GET", "/training-jobs", nil, ""), 200); len(jobs) != 0 {
		t.Fatalf("lịch sử khi AI tắt: %+v", jobs)
	}
}

// Phiên quét điện thoại báo ngưỡng model AI đang chạy (app chỉ đọc ngưỡng lúc mở phiên). Go vừa chạy: hỏi AI GET /models.
// Admin đổi version qua trang Huấn luyện: scan và training dùng chung 1 aiclient nên phiên sau hỏi lại, không báo ngưỡng
// model cũ (live test: v2 dùng 0,4 mà app ghi 0,6).
func TestScanSessionThresholdFollowsModel(t *testing.T) {
	var current, models atomic.Int32
	current.Store(1)
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch r.Method + " " + r.URL.Path {
		case "GET /models":
			models.Add(1)
			fmt.Fprintf(w, `{"current":%d,"versions":[{"version":2,"threshold":0.4,"foods":[]},{"version":1,"threshold":0.7,"foods":[]}]}`, current.Load())
		case "POST /models/2/activate":
			current.Store(2)
			fmt.Fprint(w, `{"current":2}`)
		default:
			t.Errorf("route AI ngoài dự kiến: %s %s", r.Method, r.URL.Path)
			w.WriteHeader(http.StatusNotFound)
		}
	}))
	defer ai.Close()
	f := newTrainingFixture(t, ai.URL)
	open := func(want float64, calls int32) {
		t.Helper()
		req := httptest.NewRequest("POST", "/api/v1/scan-sessions", nil)
		req.Header.Set("Authorization", "Bearer "+f.jwt["user"])
		rec := httptest.NewRecorder()
		f.router.ServeHTTP(rec, req)
		if got := trainingJSON[map[string]any](t, rec, 201)["threshold"]; got != want || models.Load() != calls {
			t.Fatalf("mở phiên: ngưỡng %v, GET /models %d lần (muốn %v, %d)", got, models.Load(), want, calls)
		}
	}
	open(0.7, 1)
	open(0.7, 1) // đã nhớ, không hỏi lại AI
	trainingJSON[map[string]int](t, f.call("admin", "POST", "/models/2/activate", nil, ""), 200)
	open(0.4, 2)
}
