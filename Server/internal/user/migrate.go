package user

import (
	"log"

	"gorm.io/gorm"
)

// Migrate tạo/cập nhật bảng users, gọi trước AutoMigrate của các bảng khác.
//
// Cột email_verified_at được thêm sau khi đã có tài khoản. Đúng lần đầu thêm cột, các tài khoản đang có
// được coi là đã xác thực (lấy created_at): chúng đều đăng ký qua OTP hoặc Google/Facebook, và nếu để NULL
// thì không ai còn gắn được Google/Facebook vào tài khoản cũ của mình.
// ponytail: tài khoản nào đã đổi email bằng PATCH /users/me lúc API đó chưa đòi OTP cũng được coi là đã xác thực.
// DB thật có người dùng thì nên bắt các tài khoản đó xác thực lại thay vì chạy bước này.
func Migrate(db *gorm.DB) error {
	m := db.Migrator()
	backfill := m.HasTable(&User{}) && !m.HasColumn(&User{}, "email_verified_at")
	if err := db.AutoMigrate(&User{}); err != nil {
		return err
	}
	if !backfill {
		return nil
	}
	res := db.Exec("UPDATE users SET email_verified_at = created_at WHERE email_verified_at IS NULL")
	if res.Error != nil {
		return res.Error
	}
	log.Printf("users: them cot email_verified_at, danh dau %d tai khoan dang co la da xac thuc email", res.RowsAffected)
	return nil
}
