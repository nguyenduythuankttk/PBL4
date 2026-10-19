package upload

import (
	"bytes"
	"context"
	"io"
	"mime/multipart"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/gin-gonic/gin"
)

func post(t *testing.T, h *Handler, field string, data []byte) *httptest.ResponseRecorder {
	t.Helper()
	var body bytes.Buffer
	w := multipart.NewWriter(&body)
	part, _ := w.CreateFormFile(field, "x.bin")
	part.Write(data)
	w.Close()

	req := httptest.NewRequest(http.MethodPost, "/uploads", &body)
	req.Header.Set("Content-Type", w.FormDataContentType())
	rec := httptest.NewRecorder()
	r := gin.New()
	r.POST("/uploads", h.Upload)
	r.ServeHTTP(rec, req)
	return rec
}

func TestUpload(t *testing.T) {
	gin.SetMode(gin.TestMode)
	png := append([]byte("\x89PNG\r\n\x1a\n"), bytes.Repeat([]byte{0}, 100)...)

	var gotKey, gotType string
	var gotBody []byte
	h := &Handler{put: func(_ context.Context, key string, r io.Reader, _ int64, ct string) (string, error) {
		gotKey, gotType = key, ct
		gotBody, _ = io.ReadAll(r)
		return "https://cdn.test/" + key, nil
	}}

	rec := post(t, h, "image", png)
	if rec.Code != http.StatusCreated || !strings.HasSuffix(gotKey, ".png") || gotType != "image/png" {
		t.Fatalf("png: code=%d key=%q type=%q", rec.Code, gotKey, gotType)
	}
	if !bytes.Equal(gotBody, png) {
		t.Fatalf("png: uploaded body differs (sniffing must not eat the first bytes)")
	}
	if !strings.Contains(rec.Body.String(), "https://cdn.test/"+gotKey) {
		t.Fatalf("png: body=%s", rec.Body)
	}

	if rec := post(t, h, "image", []byte("<?php echo 1; ?>")); rec.Code != http.StatusUnsupportedMediaType {
		t.Fatalf("php: code=%d", rec.Code)
	}
	if rec := post(t, h, "file", png); rec.Code != http.StatusBadRequest {
		t.Fatalf("wrong field: code=%d", rec.Code)
	}
	if rec := post(t, h, "image", append(png, make([]byte, maxSize)...)); rec.Code != http.StatusBadRequest {
		t.Fatalf("too large: code=%d", rec.Code)
	}
}
