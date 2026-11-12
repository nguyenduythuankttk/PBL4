// Package testdb mở database SQLite tạm cho test. Chỉ import từ file *_test.go.
package testdb

import (
	"path/filepath"
	"testing"

	"gorm.io/driver/sqlite"
	"gorm.io/gorm"
)

// Open mở SQLite tạm cho 1 test và đóng kết nối khi test xong.
// Windows không cho xoá file đang mở: thiếu bước đóng thì t.TempDir() dọn thư mục lỗi và test bị FAIL
// dù logic đúng. Cleanup chạy ngược thứ tự đăng ký nên phải gọi t.TempDir() trước khi đăng ký hàm đóng.
func Open(t *testing.T) *gorm.DB {
	t.Helper()
	dir := t.TempDir()
	db, err := gorm.Open(sqlite.Open(filepath.Join(dir, "test.db")), &gorm.Config{TranslateError: true})
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if sqlDB, err := db.DB(); err == nil {
			sqlDB.Close()
		}
	})
	return db
}
