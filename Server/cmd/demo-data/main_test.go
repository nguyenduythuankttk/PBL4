package main

import (
	"context"
	"os"
	"testing"

	"github.com/google/uuid"
	"github.com/shopspring/decimal"
	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/checkin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/menu"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

func must(t *testing.T, err error) {
	t.Helper()
	if err != nil {
		t.Fatal(err)
	}
}

// Đếm quán theo 3 điều kiện, mỗi quán 1 lần dù bán nhiều size; quán ngừng bán không tính.
func TestCheck(t *testing.T) {
	db := testdb.Open(t)
	must(t, db.AutoMigrate(&food.Food{}, &food.Size{}, &food.FoodVariant{}, &store.Store{}, &menu.Menu{}))
	pho, bun, com := food.Food{Name: "Phở", Label: "pho"}, food.Food{Name: "Bún bò Huế", Label: "bun_bo_hue"}, food.Food{Name: "Cơm tấm", Label: "com_tam"}
	for _, f := range []*food.Food{&pho, &bun, &com} {
		must(t, db.Create(f).Error)
	}
	mk := func(name string, lat, lng float64, open, close clock.Clock) uint {
		s := store.Store{Name: name, Address: "x", Latitude: lat, Longitude: lng, OpenTime: open, CloseTime: close}
		must(t, db.Create(&s).Error)
		return s.StoreID
	}
	a, b, c := mk("A", 16.06, 108.21, 360, 1260), mk("B", 16.05, 108.20, 360, 1260), mk("C", 16.07, 108.22, 1080, 120) // C mở qua đêm
	hanoi, noHours := mk("Hà Nội", 21.03, 105.85, 360, 1260), mk("Chưa giờ", 16.06, 108.21, 0, 0)
	sell := func(f food.Food, store uint, size string, on bool) {
		must(t, db.Create(&menu.Menu{FoodID: f.FoodID, StoreID: store, Size: size, Price: decimal.NewFromInt(30000), IsAvailable: on}).Error)
	}
	sell(pho, a, "S", true)
	sell(pho, a, "M", true) // cùng quán 2 size: tính 1
	sell(pho, b, "M", true)
	sell(pho, c, "M", true)
	sell(pho, hanoi, "M", false) // ngừng bán: không tính
	sell(bun, a, "M", true)
	sell(bun, hanoi, "M", true)
	sell(bun, noHours, "M", true)

	got, err := check(db, 16.0544, 108.2022, 15000)
	must(t, err)
	want := []foodCheck{
		{Label: "bun_bo_hue", Name: "Bún bò Huế", OK: 1, NoHours: 1, Outside: 1},
		{Label: "com_tam", Name: "Cơm tấm"}, // không quán nào bán: vẫn có dòng
		{Label: "pho", Name: "Phở", OK: 3},
	}
	if len(got) != len(want) {
		t.Fatalf("got %+v", got)
	}
	for i := range want {
		if got[i] != want[i] {
			t.Errorf("dòng %d: got %+v, want %+v", i, got[i], want[i])
		}
	}
}

// --reset: liệt kê đúng, --apply xoá đúng (tài khoản thử + bài Mongo + check-in; lượt quét của máy thử và của tài khoản thử
// + check-in gắn kèm),
// không đụng người thật; chạy lại thì danh sách rỗng. Phần xoá MongoDB cần PBL4_TEST_MONGO_URI.
func TestReset(t *testing.T) {
	db := testdb.Open(t)
	must(t, db.AutoMigrate(&user.User{}, &store.Store{}, &device.Device{}, &scan.Scan{}, &scan.ScanResult{}, &checkin.Checkin{}))
	thu, that := user.User{UserName: "thu", Email: "thu@x.vn"}, user.User{UserName: "that", Email: "that@x.vn"}
	must(t, db.Create(&thu).Error)
	must(t, db.Create(&that).Error)
	devThu, devThat := uint(3), uint(4)
	for _, id := range []uint{devThu, devThat} {
		must(t, db.Create(&device.Device{DeviceID: id, Name: "may", OwnerID: that.UserID, KeyHash: uuid.NewString()}).Error)
	}
	newScan := func(u user.User, dev *uint) uint {
		s := scan.Scan{UserID: u.UserID, DeviceID: dev, ImageURL: "http://img/x.jpg", Source: "ESP32"}
		if dev == nil {
			s.Source = "Phone"
		}
		must(t, db.Create(&s).Error)
		must(t, db.Create(&scan.ScanResult{ScanID: s.ScanID, Rank: 1, FoodID: 1, Confidence: 0.9}).Error)
		return s.ScanID
	}
	s1, _, phone, keep := newScan(that, &devThu), newScan(that, &devThu), newScan(thu, nil), newScan(that, &devThat)
	ci := func(u user.User, scanID *uint) {
		method := "qr"
		if scanID != nil {
			method = "scan"
		}
		st := store.Store{Name: "Quán", Address: "x", Latitude: 16.06, Longitude: 108.21, OpenTime: 360, CloseTime: 1260}
		must(t, db.Create(&st).Error) // mỗi người 1 check-in / quán: mỗi lần 1 quán
		must(t, db.Create(&checkin.Checkin{UserID: u.UserID, StoreID: st.StoreID, Method: method, ScanID: scanID, Latitude: 16.06, Longitude: 108.21}).Error)
	}
	ci(thu, nil)    // check-in giả vị trí của tài khoản thử
	ci(thu, &phone) // check-in sau lượt quét điện thoại của tài khoản thử: chỉ đếm 1 lần
	ci(that, &s1)   // check-in gắn lượt quét của máy thử (người thật nhưng dữ liệu thử)
	plan, err := planReset(db, []string{"THU@x.vn", "khong-co@x.vn"}, []uint{devThu, 99})
	must(t, err)
	if len(plan.Users) != 1 || plan.Users[0].UserID != thu.UserID || plan.UserCheckins != 2 || len(plan.Scans) != 3 ||
		plan.ScanCheckins != 1 || len(plan.NotFound) != 2 {
		t.Fatalf("plan %+v", plan)
	}

	uri := os.Getenv("PBL4_TEST_MONGO_URI")
	if uri == "" {
		t.Skip("phần --apply cần MongoDB: đặt PBL4_TEST_MONGO_URI")
	}
	ctx := context.Background()
	client, err := mongo.Connect(options.Client().ApplyURI(uri))
	must(t, err)
	mdb := client.Database("pbl4_test_" + uuid.NewString()[:8])
	t.Cleanup(func() { mdb.Drop(ctx); client.Disconnect(ctx) })
	posts := mdb.Collection("posts")
	for _, u := range []user.User{thu, that} {
		_, err := posts.InsertOne(ctx, post.Post{ID: bson.NewObjectID(), UserID: u.UserID.String()})
		must(t, err)
	}

	must(t, applyReset(ctx, db, mdb, plan))
	count := func(q *gorm.DB) int64 {
		var n int64
		must(t, q.Count(&n).Error)
		return n
	}
	if n := count(db.Model(&user.User{}).Where("user_id = ?", thu.UserID)); n != 0 {
		t.Errorf("tài khoản thử còn %d", n)
	}
	if n := count(db.Model(&user.User{}).Where("user_id = ?", that.UserID)); n != 1 {
		t.Errorf("tài khoản thật bị xoá")
	}
	if n := count(db.Model(&checkin.Checkin{})); n != 0 {
		t.Errorf("còn %d check-in thử", n)
	}
	if n := count(db.Model(&scan.Scan{})); n != 1 || count(db.Model(&scan.Scan{}).Where("scan_id = ?", keep)) != 1 {
		t.Errorf("lượt quét còn %d, phải còn đúng lượt của máy thật", n)
	}
	if n := count(db.Model(&scan.ScanResult{})); n != 1 {
		t.Errorf("kết quả quét còn %d", n)
	}
	if n, _ := posts.CountDocuments(ctx, bson.M{}); n != 1 {
		t.Errorf("bài còn %d, phải còn đúng bài của người thật", n)
	}
	again, err := planReset(db, []string{"thu@x.vn"}, []uint{devThu})
	must(t, err)
	if !again.empty() {
		t.Errorf("chạy lại vẫn còn: %+v", again)
	}
}
