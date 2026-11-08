package main

import (
	"encoding/json"
	"os"
	"regexp"
	"slices"
	"strings"
	"testing"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
)

// TestSeedData: món khớp đúng 30 lớp của model AI; quán, bài đăng, đề nghị, thiết bị chỉ dùng món/giờ/toạ độ hợp lệ.
func TestSeedData(t *testing.T) {
	raw, err := os.ReadFile("../../../AI/ai-service/model/labels.json")
	if err != nil {
		t.Skip("không đọc được labels.json của model AI:", err)
	}
	var classes []struct{ Label string }
	if err := json.Unmarshal(raw, &classes); err != nil {
		t.Fatal(err)
	}
	// labels_map.to_dish_code với tên thư mục Kaggle (vốn không dấu), vd "Bun bo Hue" -> "bun_bo_hue"
	nonAlnum := regexp.MustCompile(`[^a-z0-9]+`)
	model := map[string]bool{}
	for _, c := range classes {
		model[strings.Trim(nonAlnum.ReplaceAllString(strings.ToLower(c.Label), "_"), "_")] = true
	}
	if len(model) != 30 || len(foods) != 30 || len(byLabel) != 30 {
		t.Fatalf("model có %d lớp, seed có %d món (%d label khác nhau)", len(model), len(foods), len(byLabel))
	}
	for _, f := range foods {
		if !model[f.Label] {
			t.Errorf("món %s không phải lớp của model", f.Label)
		}
		if len(f.sizes()) == 0 || f.Desc == "" || f.Says[0] == "" || f.Says[1] == "" || f.Says[2] == "" {
			t.Errorf("món %s thiếu size, mô tả hoặc câu đánh giá", f.Label)
		}
		if len(photos[f.Label]) == 0 {
			t.Errorf("món %s chưa có ảnh", f.Label)
		}
		for _, p := range photos[f.Label] {
			if !strings.HasPrefix(p.URL, "https://upload.wikimedia.org/") || p.Author == "" || p.License == "" {
				t.Errorf("ảnh %s của %s thiếu nguồn/tác giả/giấy phép", p.URL, f.Label)
			}
		}
	}

	inDaNang := func(lat, lng float64) bool { return lat > 15.8 && lat < 16.2 && lng > 107.9 && lng < 108.4 }
	validHours := func(open, close string) bool {
		_, e1 := clock.Parse(open)
		_, e2 := clock.Parse(close)
		return e1 == nil && e2 == nil
	}
	sold := map[string]int{}
	names := map[string]bool{}
	for _, st := range stores {
		if names[st.Name] {
			t.Errorf("trùng tên quán %s", st.Name)
		}
		names[st.Name] = true
		if len(st.Foods) < 2 { // ảnh quán và ảnh bài đăng cần món thứ 2
			t.Errorf("quán %s bán ít hơn 2 món", st.Name)
		}
		for _, l := range st.Foods {
			if _, ok := byLabel[l]; !ok {
				t.Errorf("quán %s bán món lạ %s", st.Name, l)
			}
			sold[l]++
		}
		if !inDaNang(st.Lat, st.Lng) || !validHours(st.Open, st.Close) || len(st.Phone) > 20 || st.Quality < 1 || st.Quality > 5 {
			t.Errorf("quán %s sai toạ độ, giờ, số điện thoại hoặc điểm", st.Name)
		}
	}
	for _, f := range foods {
		if sold[f.Label] < 2 {
			t.Errorf("món %s chỉ có %d quán bán", f.Label, sold[f.Label])
		}
	}
	for _, p := range posts {
		i := slices.IndexFunc(stores, func(st seedStore) bool { return st.Name == p.Store })
		if i < 0 || !slices.Contains(stores[i].Foods, p.Food) {
			t.Errorf("bài đăng %q: quán %s không bán %s", p.Caption, p.Store, p.Food)
		}
	}
	for _, sg := range suggestions {
		if _, ok := byLabel[sg.Food]; !ok || names[sg.Name] || !inDaNang(sg.Lat, sg.Lng) || !validHours(sg.Open, sg.Close) {
			t.Errorf("đề nghị quán %s sai", sg.Name)
		}
	}
	for _, d := range devices {
		for _, l := range d.Foods {
			if _, ok := byLabel[l]; !ok {
				t.Errorf("thiết bị %s chụp món lạ %s", d.Name, l)
			}
		}
		if !inDaNang(d.Lat, d.Lng) {
			t.Errorf("thiết bị %s sai toạ độ", d.Name)
		}
	}
	for score := 1; score <= 5; score++ {
		if len(storeSays[score]) == 0 || len(foodSays[score]) == 0 {
			t.Errorf("thiếu câu đánh giá cho %d sao", score)
		}
	}
}
