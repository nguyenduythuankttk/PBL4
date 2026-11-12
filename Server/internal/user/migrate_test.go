package user

import (
	"testing"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/testdb"
)

// bảng users của bản trước: chưa có cột email_verified_at
type oldUser struct {
	UserID       uuid.UUID `gorm:"type:char(36);primaryKey"`
	UserName     string    `gorm:"type:varchar(255);not null"`
	PasswordHash *string   `gorm:"type:varchar(255)"`
	Avatar       *string   `gorm:"type:varchar(512)"`
	Email        string    `gorm:"type:varchar(255);not null;uniqueIndex"`
	Phone        *string   `gorm:"type:varchar(20);uniqueIndex"`
	Role         string    `gorm:"type:varchar(20);not null;default:user"`
	CreatedAt    time.Time
	UpdatedAt    time.Time
	DeletedAt    gorm.DeletedAt `gorm:"index"`
}

func (oldUser) TableName() string { return "users" }

// Nâng cấp từ bản chưa có cột: tài khoản đang có được đánh dấu đã xác thực đúng 1 lần (lúc thêm cột).
// Những lần khởi động sau không được đụng tới tài khoản chưa xác thực tạo ra sau đó.
func TestMigrateBackfillsExistingUsersOnlyWhenColumnIsAdded(t *testing.T) {
	db := testdb.Open(t)
	if err := db.AutoMigrate(&oldUser{}); err != nil {
		t.Fatal(err)
	}
	created := time.Date(2026, 10, 1, 8, 0, 0, 0, time.UTC)
	old := oldUser{UserID: uuid.New(), UserName: "cu", Email: "cu@x.vn", CreatedAt: created}
	if err := db.Create(&old).Error; err != nil {
		t.Fatal(err)
	}

	if err := Migrate(db); err != nil {
		t.Fatal(err)
	}
	var got User
	if err := db.First(&got, "user_id = ?", old.UserID).Error; err != nil {
		t.Fatal(err)
	}
	if got.EmailVerifiedAt == nil || !got.EmailVerifiedAt.Equal(created) {
		t.Fatalf("tai khoan cu: email_verified_at=%v, want %v", got.EmailVerifiedAt, created)
	}

	fresh := User{UserName: "moi", Email: "moi@x.vn"} // chưa xác thực
	if err := db.Create(&fresh).Error; err != nil {
		t.Fatal(err)
	}
	if err := Migrate(db); err != nil { // server khởi động lại
		t.Fatal(err)
	}
	var after User // biến mới: First() trên biến đã có khoá chính sẽ tự thêm điều kiện theo khoá đó
	if err := db.First(&after, "user_id = ?", fresh.UserID).Error; err != nil {
		t.Fatal(err)
	}
	if after.EmailVerifiedAt != nil {
		t.Fatalf("tai khoan tao sau khi da co cot bi danh dau da xac thuc: %v", after.EmailVerifiedAt)
	}
}

// DB mới tinh: chỉ tạo bảng.
func TestMigrateCreatesTableOnEmptyDatabase(t *testing.T) {
	db := testdb.Open(t)
	if err := Migrate(db); err != nil {
		t.Fatal(err)
	}
	u := User{UserName: "a", Email: "a@x.vn"}
	if err := db.Create(&u).Error; err != nil {
		t.Fatal(err)
	}
	var got User
	if err := db.First(&got, "user_id = ?", u.UserID).Error; err != nil || got.EmailVerifiedAt != nil {
		t.Fatalf("got %+v err=%v", got, err)
	}
}
