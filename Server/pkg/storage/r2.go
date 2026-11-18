package storage

import (
	"context"
	"io"
	"os"
	"strings"

	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"

	"github.com/nguyenduythuankttk/PBL4/server/config"
)

// R2 đẩy file lên Cloudflare R2 qua API tương thích S3.
type R2 struct {
	client    *minio.Client
	bucket    string
	publicURL string
}

func NewR2(cfg config.R2Config) (*R2, error) {
	client, err := minio.New(cfg.AccountID+".r2.cloudflarestorage.com", &minio.Options{
		Creds:  credentials.NewStaticV4(cfg.AccessKey, cfg.SecretKey, ""),
		Secure: true,
		Region: "auto",
	})
	if err != nil {
		return nil, err
	}
	return &R2{client: client, bucket: cfg.Bucket, publicURL: cfg.PublicURL}, nil
}

// Put lưu r vào bucket với tên key, trả URL public để lưu DB.
func (s *R2) Put(ctx context.Context, key string, r io.Reader, size int64, contentType string) (string, error) {
	_, err := s.client.PutObject(ctx, s.bucket, key, r, size, minio.PutObjectOptions{ContentType: contentType})
	if err != nil {
		return "", err
	}
	return s.publicURL + "/" + key, nil
}

// Owns: link do Put trả về (nằm trong bucket này).
func (s *R2) Owns(url string) bool {
	key, ok := strings.CutPrefix(url, s.publicURL+"/")
	return ok && key != "" && !strings.Contains(key, "/")
}

// Remove xoá object theo link do Put trả về; link không thuộc bucket này thì bỏ qua.
func (s *R2) Remove(ctx context.Context, url string) error {
	if !s.Owns(url) {
		return nil
	}
	key := strings.TrimPrefix(url, s.publicURL+"/")
	return s.client.RemoveObject(ctx, s.bucket, key, minio.RemoveObjectOptions{})
}

// Get đọc object theo link do Put trả về; link không thuộc bucket này -> os.ErrNotExist
func (s *R2) Get(ctx context.Context, url string) (io.ReadCloser, error) {
	if !s.Owns(url) {
		return nil, os.ErrNotExist
	}
	return s.client.GetObject(ctx, s.bucket, strings.TrimPrefix(url, s.publicURL+"/"), minio.GetObjectOptions{})
}

// List mọi object ở gốc bucket (Put không dùng thư mục con)
func (s *R2) List(ctx context.Context) ([]Object, error) {
	var out []Object
	for obj := range s.client.ListObjects(ctx, s.bucket, minio.ListObjectsOptions{}) {
		if obj.Err != nil {
			return nil, obj.Err
		}
		if !strings.HasSuffix(obj.Key, "/") {
			out = append(out, Object{URL: s.publicURL + "/" + obj.Key, Modified: obj.LastModified})
		}
	}
	return out, nil
}
