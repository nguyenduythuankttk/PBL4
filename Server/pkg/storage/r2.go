package storage

import (
	"context"
	"io"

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
