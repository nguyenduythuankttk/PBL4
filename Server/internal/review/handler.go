package review

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"gorm.io/gorm"
)

// ponytail: không xoá ảnh trên R2 khi sửa/xoá review vì link có thể trỏ tới ảnh của dữ liệu khác;
// cần dọn thì thêm bảng uploads ghi người tải để chỉ xoá ảnh của chính họ
type Handler struct {
	svc    *Service
	images *upload.Uploader
}

func NewHandler(svc *Service, images *upload.Uploader) *Handler {
	return &Handler{svc: svc, images: images}
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrReviewNotFound), errors.Is(err, store.ErrStoreNotFound), errors.Is(err, food.ErrFoodNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrEmptyUpdate):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	case errors.Is(err, gorm.ErrDuplicatedKey):
		c.JSON(http.StatusConflict, gin.H{"error": "you have already reviewed this item"})
	default:
		log.Printf("review: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

func (h *Handler) Create(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	userID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	var req CreateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	result, err := h.svc.Create(id, userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, result)
}

func (h *Handler) List(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	result, err := h.svc.List(id, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func key(c *gin.Context) (id, reviewID uint, ok bool) {
	if id, ok = httpx.ParseID(c, "id"); !ok {
		return
	}
	reviewID, ok = httpx.ParseID(c, "review_id")
	return
}

func (h *Handler) Get(c *gin.Context) {
	id, reviewID, ok := key(c)
	if !ok {
		return
	}
	result, err := h.svc.Get(id, reviewID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func (h *Handler) Update(c *gin.Context) {
	id, reviewID, ok := key(c)
	if !ok {
		return
	}
	userID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	var req UpdateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if req.ImageURLs != nil && !h.images.RequireOwned(c, *req.ImageURLs) {
		return
	}
	result, err := h.svc.Update(id, reviewID, userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func (h *Handler) Delete(c *gin.Context) {
	id, reviewID, ok := key(c)
	if !ok {
		return
	}
	userID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	if err := h.svc.Delete(id, reviewID, userID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
