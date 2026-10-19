package upload

import (
	"context"
	"io"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/storage"
)

const maxSize = 5 << 20 // 5MB cho cả body multipart

// chỉ nhận các định dạng này, đoán theo nội dung file chứ không tin header client gửi
var exts = map[string]string{
	"image/jpeg": ".jpg",
	"image/png":  ".png",
	"image/webp": ".webp",
}

type Handler struct {
	put func(ctx context.Context, key string, r io.Reader, size int64, contentType string) (string, error)
}

func NewHandler(s *storage.R2) *Handler {
	return &Handler{put: s.Put}
}

// Upload nhận multipart field "image", đẩy lên R2, trả {"url": ...} để client gửi vào image_urls / avatar_url.
func (h *Handler) Upload(c *gin.Context) {
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxSize)
	fh, err := c.FormFile("image")
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "field 'image' is required (max 5MB)"})
		return
	}
	f, err := fh.Open()
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "cannot read image"})
		return
	}
	defer f.Close()

	head := make([]byte, 512)
	n, _ := io.ReadFull(f, head)
	contentType := http.DetectContentType(head[:n])
	ext, ok := exts[contentType]
	if !ok {
		c.JSON(http.StatusUnsupportedMediaType, gin.H{"error": "only jpeg, png, webp are allowed"})
		return
	}
	if _, err := f.Seek(0, io.SeekStart); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
		return
	}

	url, err := h.put(c.Request.Context(), uuid.NewString()+ext, f, fh.Size, contentType)
	if err != nil {
		log.Printf("upload: %v", err)
		c.JSON(http.StatusBadGateway, gin.H{"error": "upload failed"})
		return
	}
	c.JSON(http.StatusCreated, gin.H{"url": url})
}
