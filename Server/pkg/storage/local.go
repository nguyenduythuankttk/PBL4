package storage

import (
	"context"
	"io"
	"os"
	"path/filepath"
	"strings"
	"time"
)

// Object: 1 file đã lưu (cmd/cleanup tìm ảnh không còn chỗ nào dùng)
type Object struct {
	URL      string
	Modified time.Time
}

// Local lưu file vào thư mục trên máy chạy server, dùng thay R2 khi demo không có Internet.
// Server phục vụ thư mục này ở đường /uploads (routes.Register).
type Local struct {
	dir       string
	publicURL string
}

func NewLocal(dir, publicURL string) (*Local, error) {
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return nil, err
	}
	return &Local{dir: dir, publicURL: strings.TrimRight(publicURL, "/")}, nil
}

// Put ghi r vào file tên key, trả URL public để lưu DB (cùng chữ ký với R2.Put).
func (s *Local) Put(ctx context.Context, key string, r io.Reader, size int64, contentType string) (string, error) {
	f, err := os.Create(filepath.Join(s.dir, key))
	if err != nil {
		return "", err
	}
	if _, err := io.Copy(f, r); err != nil {
		f.Close()
		os.Remove(f.Name())
		return "", err
	}
	if err := f.Close(); err != nil {
		return "", err
	}
	return s.publicURL + "/" + key, nil
}

// Owns: link do Put trả về (nằm trong thư mục này).
func (s *Local) Owns(url string) bool {
	key, ok := strings.CutPrefix(url, s.publicURL+"/")
	return ok && key != "" && !strings.ContainsAny(key, `/\`) && key != ".."
}

// Remove xoá file theo link do Put trả về; link không thuộc thư mục này thì bỏ qua.
func (s *Local) Remove(ctx context.Context, url string) error {
	if !s.Owns(url) {
		return nil
	}
	err := os.Remove(filepath.Join(s.dir, strings.TrimPrefix(url, s.publicURL+"/")))
	if os.IsNotExist(err) {
		return nil
	}
	return err
}

// Get mở file theo link do Put trả về (xuất dữ liệu phản hồi cho AI, N9); link không thuộc thư mục này -> os.ErrNotExist
func (s *Local) Get(ctx context.Context, url string) (io.ReadCloser, error) {
	if !s.Owns(url) {
		return nil, os.ErrNotExist
	}
	return os.Open(filepath.Join(s.dir, strings.TrimPrefix(url, s.publicURL+"/")))
}

// List mọi file trong thư mục (không đi vào thư mục con: Put không tạo thư mục con)
func (s *Local) List(ctx context.Context) ([]Object, error) {
	entries, err := os.ReadDir(s.dir)
	if err != nil {
		return nil, err
	}
	var out []Object
	for _, e := range entries {
		if info, err := e.Info(); err == nil && info.Mode().IsRegular() {
			out = append(out, Object{URL: s.publicURL + "/" + e.Name(), Modified: info.ModTime()})
		}
	}
	return out, nil
}
