package routes

import (
	"path/filepath"
	"testing"

	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
)

// testDB mở SQLite tạm và đóng khi test xong. Không đóng thì Windows không xoá được file DB
// đang mở lúc dọn t.TempDir(), test báo FAIL dù logic đúng.
func testDB(t *testing.T) *gorm.DB {
	t.Helper()
	db, err := gorm.Open(sqlite.Open(filepath.Join(t.TempDir(), "test.db")), &gorm.Config{TranslateError: true})
	if err != nil {
		t.Fatal(err)
	}
	sqlDB, err := db.DB()
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { sqlDB.Close() }) // chạy trước bước xoá TempDir (Cleanup chạy ngược thứ tự đăng ký)
	return db
}
