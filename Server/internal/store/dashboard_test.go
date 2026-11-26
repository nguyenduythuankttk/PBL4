package store

import (
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
	"testing"
	"time"
)

func TestSellerDashboard(t *testing.T) {
	db := testdb.Open(t)
	exec := func(query string, args ...any) {
		t.Helper()
		if err := db.Exec(query, args...).Error; err != nil {
			t.Fatal(err)
		}
	}
	exec("CREATE TABLE checkins (store_id INTEGER, method TEXT, created_at DATETIME, scan_id INTEGER)")
	exec("CREATE TABLE scans (scan_id INTEGER PRIMARY KEY, confirmed_food_id INTEGER)")
	exec("CREATE TABLE scan_results (scan_id INTEGER, rank INTEGER, food_id INTEGER)")
	exec("CREATE TABLE foods (food_id INTEGER PRIMARY KEY, name TEXT, label TEXT)")
	exec("CREATE TABLE food_translations (food_id INTEGER, lang TEXT, name TEXT)")
	for i := 1; i <= 7; i++ {
		exec("INSERT INTO foods VALUES (?, 'Món', 'mon' || ?)", i, i)
		exec("INSERT INTO scans VALUES (?, NULL)", i)
		exec("INSERT INTO scan_results VALUES (?, 1, ?)", i, i)
	}
	exec("UPDATE scans SET confirmed_food_id=2 WHERE scan_id=1")
	exec("INSERT INTO food_translations VALUES (2,'en','Dish two'),(3,'vi','Món ba')")
	vn := time.FixedZone("VN", 7*60*60)
	today := time.Date(2026, 11, 26, 0, 0, 0, 0, vn)
	add := func(id, days int, method string, scan any) {
		exec("INSERT INTO checkins VALUES (?,?,?,?)", id, method, today.AddDate(0, 0, days), scan)
	}
	for i := 1; i <= 7; i++ {
		add(1, -6, "scan", i)
	}
	add(1, 0, "qr", nil)
	add(1, -29, "qr", nil)
	add(1, -30, "qr", nil)
	add(1, 1, "scan", 3)
	add(2, 0, "scan", 3)
	st := Store{StoreID: 1}
	for _, tc := range []struct {
		span            string
		days, total, qr int
	}{{"7d", 7, 8, 1}, {"30d", 30, 9, 2}} {
		res, err := dashboard(db, &st, tc.span, tc.days, today, "en")
		if err != nil {
			t.Fatal(err)
		}
		if res.Range != tc.span || res.Checkins.Total != tc.total || res.Checkins.ByMethod["qr"] != tc.qr || res.Checkins.ByMethod["scan"] != 7 || len(res.Checkins.Daily) != tc.days {
			t.Fatalf("range %s: %+v", tc.span, res)
		}
		for i, day := range res.Checkins.Daily {
			offset := 1 - tc.days + i
			want := 0
			switch offset {
			case -6:
				want = 7
			case -29, 0:
				want = 1
			}
			if day.Date != today.AddDate(0, 0, offset).Format(time.DateOnly) || day.Count != want {
				t.Fatalf("day %d: %+v", i, day)
			}
		}
		if res.From != res.Checkins.Daily[0].Date || res.To != res.Checkins.Daily[tc.days-1].Date {
			t.Fatal(res.From, res.To)
		}
		top := res.TopFoods
		if len(top) != 5 || top[0] != (foodCount{2, "mon2", "Dish two", 2}) || top[1].Name != "Món ba" || top[4].FoodID != 6 {
			t.Fatalf("top foods: %+v", top)
		}
	}
	for _, tc := range []struct {
		count   int
		average float64
		hidden  *time.Time
		status  string
	}{{0, 0, nil, "safe"}, {10, 3.5, nil, "safe"}, {1, 3, nil, "at_risk"}, {1, 5, &today, "hidden"}} {
		empty := Store{StoreID: 3, RatingCount: tc.count, Rating: tc.average, HiddenAt: tc.hidden}
		res, err := dashboard(db, &empty, "7d", 7, today, "vi")
		if err != nil {
			t.Fatal(err)
		}
		if res.Visibility.Status != tc.status || res.Visibility.MinReviews != 10 || res.Visibility.MinRating != 3.5 || res.Visibility.HiddenAt != tc.hidden || res.TopFoods == nil || len(res.TopFoods) != 0 || res.Rating.Average != tc.average || res.Rating.Count != tc.count {
			t.Fatalf("empty store: %+v", res)
		}
	}
}
