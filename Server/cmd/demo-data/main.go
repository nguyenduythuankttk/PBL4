// Kiểm dữ liệu demo và dọn dữ liệu thử trước buổi demo (đợt 5 B8). Không tạo gì mới, chạy lại bao nhiêu lần cũng được.
//
//	cd Server && go run ./cmd/demo-data
//	    kiểm: mỗi món có ≥ 3 quán đang bán, quán có giờ mở cửa, nằm trong vùng demo (mặc định Đà Nẵng, bán kính 15 km)
//	cd Server && go run ./cmd/demo-data --lat 16.0748 --lng 108.1527 --ban-kinh-km 5
//	    vùng demo khác
//	cd Server && go run ./cmd/demo-data --reset --emails thu1@x.vn,thu2@x.vn --devices 3,4
//	    CHỈ LIỆT KÊ dữ liệu thử sẽ xoá; thêm --apply mới xoá đúng những thứ vừa liệt kê
//
// Không bịa quán: món thiếu quán chỉ được liệt kê, để người dùng thêm quán thật trên web admin, hoặc tạo quán ghi rõ
// "Quán demo …" (nút "Tạo quán demo tại đây" ở trang In mã QR đặt đúng toạ độ phòng bảo vệ).
//
// --reset xoá (mặc định chỉ liệt kê, như cmd/cleanup):
//   - tài khoản thử theo email: như DELETE /users/me (bài, bình luận, đánh giá trong MongoDB, rồi tài khoản);
//   - check-in của các tài khoản đó (check-in giả vị trí lúc thử);
//   - lượt quét thử: của máy thử theo mã máy và của tài khoản thử (quét bằng điện thoại), kèm check-in gắn với chúng.
//
// Ảnh của bài / lượt quét đã xoá thành file không ai dùng: go run ./cmd/cleanup dọn (chỉ tính ảnh cũ hơn 24 giờ).
// Đọc Server/.env như cmd/api.
package main

import (
	"context"
	"flag"
	"fmt"
	"log"
	"os"
	"slices"
	"strconv"
	"strings"
	"text/tabwriter"

	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"
	"gorm.io/gorm/logger"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/checkin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/review"
	"github.com/nguyenduythuankttk/PBL4/server/internal/scan"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/geo"
)

const minStores = 3

func main() {
	lat := flag.Float64("lat", 16.0544, "vĩ độ tâm vùng demo (mặc định trung tâm Đà Nẵng)")
	lng := flag.Float64("lng", 108.2022, "kinh độ tâm vùng demo")
	radiusKm := flag.Float64("ban-kinh-km", 15, "bán kính vùng demo (km)")
	reset := flag.Bool("reset", false, "liệt kê dữ liệu thử (--emails, --devices) để xoá")
	emails := flag.String("emails", "", "email tài khoản thử, ngăn bằng dấu phẩy (dùng với --reset)")
	devices := flag.String("devices", "", "mã máy quét thử, ngăn bằng dấu phẩy (dùng với --reset)")
	apply := flag.Bool("apply", false, "xoá những thứ --reset liệt kê (mặc định chỉ liệt kê)")
	flag.Parse()

	cfg := config.Load()
	db, err := gorm.Open(mysql.Open(cfg.DB.DSN()), &gorm.Config{TranslateError: true, Logger: logger.Default.LogMode(logger.Silent)})
	if err != nil {
		log.Fatalf("Khong ket noi duoc MySQL: %v", err)
	}

	if !*reset {
		rows, err := check(db, *lat, *lng, *radiusKm*1000)
		if err != nil {
			log.Fatal(err)
		}
		if !printCheck(os.Stdout, rows, *lat, *lng, *radiusKm) {
			os.Exit(1)
		}
		return
	}

	ids, err := parseIDs(*devices)
	if err != nil {
		log.Fatalf("--devices: %v", err)
	}
	plan, err := planReset(db, splitList(*emails), ids)
	if err != nil {
		log.Fatal(err)
	}
	plan.print(os.Stdout)
	if !*apply || plan.empty() {
		if !plan.empty() {
			fmt.Println("\nChưa xoá gì. Kiểm danh sách trên rồi chạy lại với --apply.")
		}
		return
	}
	ctx := context.Background()
	mclient, err := mongo.Connect(options.Client().ApplyURI(cfg.Mongo.URI))
	if err != nil {
		log.Fatalf("Khong ket noi duoc MongoDB: %v", err)
	}
	defer mclient.Disconnect(ctx)
	if err := applyReset(ctx, db, mclient.Database(cfg.Mongo.DB), plan); err != nil {
		log.Fatalf("Xoá dở dang (chạy lại lệnh để xoá nốt): %v", err)
	}
	fmt.Println("\nĐã xoá. Ảnh không còn ai dùng: go run ./cmd/cleanup dọn được sau 24 giờ (ảnh mới tải lên chưa tính là mồ côi).")
}

// ---------------- kiểm 30 món ----------------

type foodCheck struct {
	Label, Name string
	OK          int // quán đạt: đang bán, có giờ mở cửa, trong vùng demo
	NoHours     int // đang bán nhưng giờ mở = giờ đóng (không bao giờ hiện "đang mở")
	Outside     int // đang bán nhưng ngoài vùng demo
}

// check: mỗi món, đếm quán đang bán theo 3 điều kiện (1 truy vấn, mỗi quán đếm 1 lần dù bán nhiều size)
func check(db *gorm.DB, lat, lng, radiusM float64) ([]foodCheck, error) {
	var rows []struct {
		FoodID              uint
		Label, Name         string
		StoreID             *uint
		Latitude, Longitude *float64
		OpenTime, CloseTime *int
	}
	err := db.Raw(`SELECT f.food_id, f.label, f.name, s.store_id, s.latitude, s.longitude, s.open_time, s.close_time
		FROM foods f
		LEFT JOIN menus m ON m.food_id = f.food_id AND m.is_available = ?
		LEFT JOIN stores s ON s.store_id = m.store_id
		ORDER BY f.label, s.store_id`, true).Scan(&rows).Error
	if err != nil {
		return nil, err
	}
	var out []foodCheck
	seen := map[[2]uint]bool{}
	for _, r := range rows {
		if len(out) == 0 || out[len(out)-1].Label != r.Label {
			out = append(out, foodCheck{Label: r.Label, Name: r.Name})
		}
		if r.StoreID == nil || seen[[2]uint{r.FoodID, *r.StoreID}] {
			continue
		}
		seen[[2]uint{r.FoodID, *r.StoreID}] = true
		c := &out[len(out)-1]
		switch {
		case *r.OpenTime == *r.CloseTime:
			c.NoHours++
		case geo.DistanceM(lat, lng, *r.Latitude, *r.Longitude) > radiusM:
			c.Outside++
		default:
			c.OK++
		}
	}
	return out, nil
}

// printCheck in bảng; false khi có món chưa đủ quán
func printCheck(w *os.File, rows []foodCheck, lat, lng, radiusKm float64) bool {
	fmt.Fprintf(w, "Vùng demo: (%.4f, %.4f), bán kính %.0f km. Món cần ≥ %d quán đang bán, có giờ mở cửa, trong vùng.\n\n", lat, lng, radiusKm, minStores)
	tw := tabwriter.NewWriter(w, 0, 0, 2, ' ', 0)
	fmt.Fprintln(tw, "MÃ MÓN\tTÊN\tQUÁN ĐẠT\tTHIẾU GIỜ\tNGOÀI VÙNG\t")
	var missing []string
	for _, r := range rows {
		mark := ""
		if r.OK < minStores {
			mark = "THIẾU"
			missing = append(missing, r.Label)
		}
		fmt.Fprintf(tw, "%s\t%s\t%d\t%d\t%d\t%s\n", r.Label, r.Name, r.OK, r.NoHours, r.Outside, mark)
	}
	tw.Flush()
	fmt.Fprintf(w, "\n%d / %d món đủ ≥ %d quán.\n", len(rows)-len(missing), len(rows), minStores)
	if len(missing) > 0 {
		fmt.Fprintf(w, "Món thiếu quán: %s\n", strings.Join(missing, ", "))
		fmt.Fprintln(w, "Thêm món vào menu quán thật (web admin > Quán ăn & menu), hoặc tạo quán ghi rõ \"Quán demo …\". Không bịa quán thật.")
	}
	return len(missing) == 0
}

// ---------------- dọn dữ liệu thử ----------------

type resetPlan struct {
	Users        []user.User
	UserCheckins int64
	Scans        []uint
	ScanCheckins int64
	NotFound     []string
}

func (p *resetPlan) empty() bool {
	return len(p.Users) == 0 && p.UserCheckins == 0 && len(p.Scans) == 0 && p.ScanCheckins == 0
}

func planReset(db *gorm.DB, emails []string, devices []uint) (*resetPlan, error) {
	p := &resetPlan{}
	var ids []string // user_id của tài khoản thử
	if len(emails) > 0 {
		lower := make([]string, len(emails))
		for i, e := range emails {
			lower[i] = strings.ToLower(e)
		}
		if err := db.Where("LOWER(email) IN ?", lower).Order("email").Find(&p.Users).Error; err != nil {
			return nil, err
		}
		found := map[string]bool{}
		for _, u := range p.Users {
			found[strings.ToLower(u.Email)] = true
			ids = append(ids, u.UserID.String())
		}
		for _, e := range emails {
			if !found[strings.ToLower(e)] {
				p.NotFound = append(p.NotFound, "email "+e)
			}
		}
		if len(ids) > 0 {
			if err := db.Model(&checkin.Checkin{}).Where("user_id IN ?", ids).Count(&p.UserCheckins).Error; err != nil {
				return nil, err
			}
		}
	}
	if len(devices) > 0 {
		var known []uint
		if err := db.Table("devices").Where("device_id IN ?", devices).Pluck("device_id", &known).Error; err != nil {
			return nil, err
		}
		for _, d := range devices {
			if !slices.Contains(known, d) {
				p.NotFound = append(p.NotFound, fmt.Sprintf("máy #%d", d))
			}
		}
	}
	// lượt quét thử: của máy thử, hoặc của tài khoản thử (quét bằng điện thoại)
	var cond []string
	var args []any
	if len(devices) > 0 {
		cond, args = append(cond, "device_id IN ?"), append(args, devices)
	}
	if len(ids) > 0 {
		cond, args = append(cond, "user_id IN ?"), append(args, ids)
	}
	if len(cond) > 0 {
		if err := db.Model(&scan.Scan{}).Where(strings.Join(cond, " OR "), args...).Order("scan_id").Pluck("scan_id", &p.Scans).Error; err != nil {
			return nil, err
		}
	}
	if len(p.Scans) > 0 {
		q := db.Model(&checkin.Checkin{}).Where("scan_id IN ?", p.Scans)
		if len(ids) > 0 {
			q = q.Where("user_id NOT IN ?", ids) // check-in của tài khoản thử đã đếm ở trên
		}
		if err := q.Count(&p.ScanCheckins).Error; err != nil {
			return nil, err
		}
	}
	return p, nil
}

func (p *resetPlan) print(w *os.File) {
	fmt.Fprintf(w, "Tài khoản thử: %d\n", len(p.Users))
	for _, u := range p.Users {
		fmt.Fprintf(w, "  %s  %s  (%s)\n", u.UserID, u.Email, u.UserName)
	}
	fmt.Fprintf(w, "Check-in của các tài khoản đó: %d\n", p.UserCheckins)
	fmt.Fprintf(w, "Lượt quét thử (của máy thử hoặc tài khoản thử): %d\n", len(p.Scans))
	fmt.Fprintf(w, "Check-in khác gắn với các lượt quét đó: %d\n", p.ScanCheckins)
	if len(p.NotFound) > 0 {
		fmt.Fprintf(w, "Không tìm thấy (bỏ qua): %s\n", strings.Join(p.NotFound, ", "))
	}
}

// applyReset xoá MongoDB trước MySQL: lỗi giữa chừng thì tài khoản vẫn còn, chạy lại lệnh là xoá nốt được.
func applyReset(ctx context.Context, db *gorm.DB, mdb *mongo.Database, p *resetPlan) error {
	posts := post.NewRepository(db, mdb)
	reviews := []*review.Repository{review.NewRepository(db, mdb, review.StoreTarget), review.NewRepository(db, mdb, review.FoodTarget)}
	users := user.NewRepository(db)
	for _, u := range p.Users {
		id := u.UserID.String()
		if _, err := posts.DeleteByUser(ctx, id); err != nil {
			return fmt.Errorf("xoá bài của %s: %w", u.Email, err)
		}
		for _, r := range reviews {
			if _, err := r.DeleteByUser(ctx, id); err != nil {
				return fmt.Errorf("xoá đánh giá của %s: %w", u.Email, err)
			}
		}
		// tài khoản xoá mềm (như DELETE /users/me) nên check-in không tự xoá theo khoá ngoại: xoá trước
		if err := db.Where("user_id = ?", id).Delete(&checkin.Checkin{}).Error; err != nil {
			return err
		}
		if err := users.Delete(u.UserID); err != nil {
			return fmt.Errorf("xoá tài khoản %s: %w", u.Email, err)
		}
	}
	if len(p.Scans) == 0 {
		return nil
	}
	return db.Transaction(func(tx *gorm.DB) error {
		if err := tx.Where("scan_id IN ?", p.Scans).Delete(&checkin.Checkin{}).Error; err != nil {
			return err
		}
		if err := tx.Where("scan_id IN ?", p.Scans).Delete(&scan.ScanResult{}).Error; err != nil {
			return err
		}
		return tx.Where("scan_id IN ?", p.Scans).Delete(&scan.Scan{}).Error
	})
}

func splitList(s string) []string {
	var out []string
	for _, part := range strings.Split(s, ",") {
		if part = strings.TrimSpace(part); part != "" {
			out = append(out, part)
		}
	}
	return out
}

func parseIDs(s string) ([]uint, error) {
	var out []uint
	for _, part := range splitList(s) {
		n, err := strconv.ParseUint(strings.TrimPrefix(part, "#"), 10, 64)
		if err != nil || n == 0 {
			return nil, fmt.Errorf("mã máy không hợp lệ: %q", part)
		}
		out = append(out, uint(n))
	}
	return out, nil
}
