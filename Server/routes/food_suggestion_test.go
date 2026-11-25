package routes

import (
	"bytes"
	"encoding/json"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// Gợi ý cùng tên bỏ dấu gom thành 1 hàng, mỗi người tính 1 lần; món đã có thì 409; admin xoá cả nhóm.
func TestFoodSuggestionsGroupDuplicates(t *testing.T) {
	db := testdb.Open(t)
	if err := db.AutoMigrate(&user.User{}, &food.Food{}, &food.Suggestion{}); err != nil {
		t.Fatal(err)
	}
	a := &user.User{UserName: "a", Email: "a@x.vn"}
	b := &user.User{UserName: "b", Email: "b@x.vn"}
	if err := db.Create(a).Error; err != nil {
		t.Fatal(err)
	}
	if err := db.Create(b).Error; err != nil {
		t.Fatal(err)
	}
	if err := db.Create(&food.Food{Name: "Phở", Label: "pho"}).Error; err != nil {
		t.Fatal(err)
	}
	gin.SetMode(gin.TestMode)
	r := gin.New()
	cfg := &config.Config{JWT: config.JWTConfig{Secert: "test"}}
	api := r.Group("/api/v1")
	registerFood(api, api.Group("/admin"), db, cfg, nil, nil) // admin không qua middleware: test logic, quyền do RequireRole lo
	token := func(u *user.User) string {
		tok, err := jwt.NewWithClaims(jwt.SigningMethodHS256, middleware.Claims{Role: "user", RegisteredClaims: jwt.RegisteredClaims{
			Subject: u.UserID.String(), ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
		}}).SignedString([]byte("test"))
		if err != nil {
			t.Fatal(err)
		}
		return tok
	}
	call := func(u *user.User, method, path, body string) *httptest.ResponseRecorder {
		req := httptest.NewRequest(method, "/api/v1"+path, bytes.NewBufferString(body))
		if u != nil {
			req.Header.Set("Authorization", "Bearer "+token(u))
		}
		req.Header.Set("Content-Type", "application/json")
		w := httptest.NewRecorder()
		r.ServeHTTP(w, req)
		return w
	}
	suggest := func(u *user.User, name string, want int) food.SuggestionGroup {
		w := call(u, "POST", "/food-suggestions", `{"name":"`+name+`"}`)
		if w.Code != want {
			t.Fatalf("POST %q: %d %s, want %d", name, w.Code, w.Body, want)
		}
		var g food.SuggestionGroup
		_ = json.Unmarshal(w.Body.Bytes(), &g)
		return g
	}

	if g := suggest(a, "Bún chả", 201); g.Key != "bun_cha" || g.Count != 1 || !g.Mine {
		t.Fatalf("first: %+v", g)
	}
	if g := suggest(a, " bun  cha ", 200); g.Count != 1 {
		t.Fatalf("same user again must not count twice: %+v", g)
	}
	if g := suggest(b, "BÚN CHẢ", 201); g.Count != 2 || g.Name != "Bún chả" {
		t.Fatalf("second user: %+v", g)
	}
	suggest(b, "Bánh xèo", 201)
	suggest(b, "phở", 409) // trùng món "Phở" đã có
	suggest(b, "!!!", 400)
	if w := call(nil, "GET", "/food-suggestions", ""); w.Code != 401 {
		t.Fatalf("GET without login: %d", w.Code)
	}

	var mine []food.SuggestionGroup
	_ = json.Unmarshal(call(a, "GET", "/food-suggestions", "").Body.Bytes(), &mine)
	if len(mine) != 2 || mine[0].Key != "bun_cha" || mine[0].Count != 2 || !mine[0].Mine || mine[1].Mine || mine[0].Items != nil {
		t.Fatalf("user list: %+v", mine)
	}
	var all []food.SuggestionGroup
	_ = json.Unmarshal(call(nil, "GET", "/admin/food-suggestions", "").Body.Bytes(), &all)
	if len(all) != 2 || len(all[0].Items) != 2 {
		t.Fatalf("admin list: %+v", all)
	}

	// tài khoản bị xoá (xoá mềm, CASCADE không chạy): phiếu của người đó không còn được đếm
	if err := db.Delete(b).Error; err != nil {
		t.Fatal(err)
	}
	mine = nil
	_ = json.Unmarshal(call(a, "GET", "/food-suggestions", "").Body.Bytes(), &mine)
	if len(mine) != 1 || mine[0].Key != "bun_cha" || mine[0].Count != 1 {
		t.Fatalf("user list after b deleted: %+v", mine)
	}
	all = nil
	_ = json.Unmarshal(call(nil, "GET", "/admin/food-suggestions", "").Body.Bytes(), &all)
	if len(all) != 1 || len(all[0].Items) != 1 {
		t.Fatalf("admin list after b deleted: %+v", all)
	}

	if w := call(nil, "DELETE", "/admin/food-suggestions/bun_cha", ""); w.Code != 204 {
		t.Fatalf("DELETE: %d %s", w.Code, w.Body)
	}
	if w := call(nil, "DELETE", "/admin/food-suggestions/bun_cha", ""); w.Code != 404 {
		t.Fatalf("DELETE again: %d", w.Code)
	}
}

func TestSuggestionKey(t *testing.T) {
	for in, want := range map[string]string{"Bún bò Huế": "bun_bo_hue", "  ĐẬU hũ - chiên ": "dau_hu_chien", "Phở": "pho", "!!": "", "寿司": "寿司"} {
		if got := food.SuggestionKey(in); got != want {
			t.Errorf("SuggestionKey(%q) = %q, want %q", in, got, want)
		}
	}
}
