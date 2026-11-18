package food

import (
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// Test bắt buộc của HOP-DONG-DA-NGON-NGU mục 4.4 + số truy vấn DB của GET /foods (N2-S3).

func newI18nDB(t *testing.T) *gorm.DB {
	t.Helper()
	db := testdb.Open(t)
	sqlDB, _ := db.DB()
	sqlDB.SetMaxOpenConns(1) // PRAGMA chỉ có hiệu lực trên 1 kết nối: giữ đúng 1 kết nối để thử ON DELETE CASCADE
	if err := db.Exec("PRAGMA foreign_keys = ON").Error; err != nil {
		t.Fatal(err)
	}
	if err := db.AutoMigrate(&Food{}, &FoodImage{}, &Size{}, &FoodVariant{}, &FoodTranslation{}, &FoodAllergen{}); err != nil {
		t.Fatal(err)
	}
	if err := SeedSizes(db); err != nil {
		t.Fatal(err)
	}
	return db
}

func newI18nRouter(db *gorm.DB) *gin.Engine {
	gin.SetMode(gin.TestMode)
	h := NewHandler(NewService(NewRepository(db)), nil)
	r := gin.New()
	r.GET("/foods", h.ListFoods)
	r.GET("/foods/:id", h.GetFood)
	return r
}

type call struct {
	method, path, body string
	header             map[string]string
}

func do(t *testing.T, r http.Handler, c call) (*httptest.ResponseRecorder, map[string]any) {
	t.Helper()
	req := httptest.NewRequest(c.method, c.path, strings.NewReader(c.body))
	req.Header.Set("Content-Type", "application/json")
	for k, v := range c.header {
		req.Header.Set(k, v)
	}
	w := httptest.NewRecorder()
	r.ServeHTTP(w, req)
	var out map[string]any
	json.Unmarshal(w.Body.Bytes(), &out)
	return w, out
}

// mì quảng có vi + en (en không có mô tả), chưa có ja
func seedMiQuang(t *testing.T, db *gorm.DB) uint {
	t.Helper()
	desc := "Mì sợi to, nước dùng ít"
	f := Food{Name: "Mì Quảng", Label: "mi_quang", Description: &desc}
	if err := db.Create(&f).Error; err != nil {
		t.Fatal(err)
	}
	if err := BackfillVI(db); err != nil {
		t.Fatal(err)
	}
	if err := db.Create(&FoodTranslation{FoodID: f.FoodID, Lang: "en", Name: "Mi Quang noodles", Ingredients: []string{"rice noodles", "pork"}}).Error; err != nil {
		t.Fatal(err)
	}
	if err := db.Create(&[]FoodAllergen{{f.FoodID, "fish_sauce"}, {f.FoodID, "peanut"}}).Error; err != nil {
		t.Fatal(err)
	}
	return f.FoodID
}

func TestPickLangAndFallback(t *testing.T) {
	db := newI18nDB(t)
	id := seedMiQuang(t, db)
	r := newI18nRouter(db)
	path := fmt.Sprintf("/foods/%d", id)

	for _, tc := range []struct {
		name, query, accept, wantName, wantLang, wantHeader string
	}{
		{"mac dinh vi", "", "", "Mì Quảng", "vi", "vi"},
		{"header en", "", "en-US,en;q=0.9", "Mi Quang noodles", "en", "en"},
		{"header lay ma dau tien khop", "", "fr-FR, ja;q=0.5, en;q=0.9", "Mì Quảng", "vi", "vi"}, // ja chưa có -> lùi vi
		{"?lang thang header", "?lang=en", "ja", "Mi Quang noodles", "en", "en"},
		{"ma la -> vi, khong loi", "?lang=xx", "en", "Mì Quảng", "vi", "vi"},
		{"thieu ja -> lui vi", "?lang=ja", "", "Mì Quảng", "vi", "vi"},
	} {
		t.Run(tc.name, func(t *testing.T) {
			w, out := do(t, r, call{method: "GET", path: path + tc.query, header: map[string]string{"Accept-Language": tc.accept}})
			if w.Code != 200 || out["name"] != tc.wantName || out["lang"] != tc.wantLang || w.Header().Get("Content-Language") != tc.wantHeader {
				t.Fatalf("%d name=%v lang=%v Content-Language=%q", w.Code, out["name"], out["lang"], w.Header().Get("Content-Language"))
			}
			if out["name_vi"] != "Mì Quảng" || out["label"] != "mi_quang" {
				t.Fatalf("truong cu / name_vi sai: %v", out)
			}
		})
	}

	// lùi theo từng trường: en có tên + thành phần, chưa có mô tả -> mô tả vi
	_, out := do(t, r, call{method: "GET", path: path + "?lang=en"})
	if out["description"] != "Mì sợi to, nước dùng ít" || fmt.Sprint(out["ingredients"]) != "[rice noodles pork]" {
		t.Fatalf("lui tung truong: %v / %v", out["description"], out["ingredients"])
	}
	if fmt.Sprint(out["allergens"]) != "[peanut fish_sauce]" || fmt.Sprint(out["available_langs"]) != "[vi en]" {
		t.Fatalf("di ung theo thu tu bang ma / available_langs: %v %v", out["allergens"], out["available_langs"])
	}

	// ?lang=all: name giữ bản vi, chỉ có tiếng đã có
	w, out := do(t, r, call{method: "GET", path: path + "?lang=all"})
	names, _ := out["names"].(map[string]any)
	reviewed, _ := out["reviewed"].(map[string]any)
	if out["name"] != "Mì Quảng" || names["en"] != "Mi Quang noodles" || names["ja"] != nil || reviewed["vi"] != true || reviewed["en"] != false {
		t.Fatalf("lang=all: %v", out)
	}
	if ing, _ := out["ingredients"].(map[string]any); fmt.Sprint(ing["en"]) != "[rice noodles pork]" || w.Header().Get("Content-Language") != "vi, en, ja" {
		t.Fatalf("lang=all ingredients / header: %v %q", out["ingredients"], w.Header().Get("Content-Language"))
	}
}

func TestListSearchMissingAndQueryCount(t *testing.T) {
	db := newI18nDB(t)
	seedMiQuang(t, db)
	for i := 0; i < 29; i++ {
		db.Create(&Food{Name: fmt.Sprintf("Món %02d", i), Label: fmt.Sprintf("mon_%02d", i),
			Images: []FoodImage{{URL: "http://img/a.jpg", IsCover: true}}, Variants: []FoodVariant{{SizeCode: "M"}}})
	}
	BackfillVI(db)
	r := newI18nRouter(db)

	// tìm theo tên tiếng Anh vẫn ra (q khớp mọi tiếng)
	if _, out := do(t, r, call{method: "GET", path: "/foods?q=noodles&lang=en"}); out["total"] != 1.0 {
		t.Fatalf("tim tieng Anh: %v", out)
	}
	// lọc thiếu bản dịch cho web admin
	if _, out := do(t, r, call{method: "GET", path: "/foods?missing=en"}); out["total"] != 29.0 {
		t.Fatalf("missing=en: %v", out["total"])
	}
	if _, out := do(t, r, call{method: "GET", path: "/foods?missing=ja"}); out["total"] != 30.0 {
		t.Fatalf("missing=ja: %v", out["total"])
	}
	if w, _ := do(t, r, call{method: "GET", path: "/foods?missing=fr"}); w.Code != 400 {
		t.Fatalf("missing=fr: %d", w.Code)
	}

	// đếm truy vấn: không N+1, trang 1 món và trang 30 món cùng số truy vấn
	var n int
	db.Callback().Query().Before("gorm:query").Register("dem", func(*gorm.DB) { n++ })
	db.Callback().Row().Before("gorm:row").Register("dem_row", func(*gorm.DB) { n++ })
	count := func(path string) int {
		n = 0
		if w, _ := do(t, r, call{method: "GET", path: path}); w.Code != 200 {
			t.Fatalf("%s: %d", path, w.Code)
		}
		return n
	}
	one, all, allLang := count("/foods?size=1&lang=en"), count("/foods?size=30&lang=en"), count("/foods?size=30&lang=all")
	t.Logf("GET /foods: size=1 -> %d truy van, size=30 -> %d, size=30&lang=all -> %d", one, all, allLang)
	if one != all || all != allLang || all > 6 {
		t.Fatalf("so truy van: size=1 %d, size=30 %d, lang=all %d (muon bang nhau, <= 6)", one, all, allLang)
	}
}
