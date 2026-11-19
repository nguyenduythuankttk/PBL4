package routes

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"testing"

	"github.com/gin-gonic/gin"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// MySQL / MongoDB hỏng -> 503; AI hỏng -> 200 + "ai": "down".
func TestHealth(t *testing.T) {
	db := testdb.Open(t)
	ai := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/health" {
			w.WriteHeader(http.StatusNotFound)
		}
	}))
	t.Cleanup(ai.Close)
	gin.SetMode(gin.TestMode)
	get := func(mdb *mongo.Database, aiURL string, want int) map[string]any {
		t.Helper()
		r := gin.New()
		r.GET("/health", health(db, mdb, aiURL))
		w := httptest.NewRecorder()
		r.ServeHTTP(w, httptest.NewRequest("GET", "/health", nil))
		var out map[string]any
		json.Unmarshal(w.Body.Bytes(), &out)
		if w.Code != want {
			t.Fatalf("muon %d, nhan %d %v", want, w.Code, out)
		}
		return out
	}

	// không có MongoDB
	out := get(nil, ai.URL, 503)
	if out["status"] != "down" || out["mysql"] != "ok" || out["mongo"] != "down" || out["ai"] != "ok" || out["version"] == "" {
		t.Fatalf("mongo hong: %v", out)
	}
	uri := os.Getenv("PBL4_TEST_MONGO_URI")
	if uri == "" {
		t.Skip("đặt PBL4_TEST_MONGO_URI để kiểm trường hợp đủ MySQL + MongoDB")
	}
	client, err := mongo.Connect(options.Client().ApplyURI(uri))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { client.Disconnect(t.Context()) })
	mdb := client.Database("pbl4_health")
	if out := get(mdb, ai.URL, 200); out["status"] != "ok" || out["mongo"] != "ok" || out["ai"] != "ok" {
		t.Fatalf("du ca: %v", out)
	}
	if out := get(mdb, "http://127.0.0.1:1", 200); out["ai"] != "down" {
		t.Fatalf("AI tat: %v", out)
	}
	sqlDB, _ := db.DB()
	sqlDB.Close()
	if out := get(mdb, ai.URL, 503); out["mysql"] != "down" {
		t.Fatalf("MySQL hong: %v", out)
	}
}
