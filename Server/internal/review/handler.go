package review

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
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
	case mongo.IsDuplicateKeyError(err):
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
		httpx.BindError(c, err)
		return
	}
	if !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	result, err := h.svc.Create(c.Request.Context(), id, userID, &req)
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
		httpx.BindError(c, err)
		return
	}
	result, err := h.svc.List(c.Request.Context(), viewer(c), id, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

// viewer: user_id khi request có token (OptionalAuth), "" với khách
func viewer(c *gin.Context) string {
	if id, ok := middleware.UserID(c); ok {
		return id.String()
	}
	return ""
}

// Parent: đánh giá trong URL, cho route react + trả lời dùng chung (post.Replies)
func (h *Handler) Parent(c *gin.Context) (post.Parent, bool) {
	id, reviewID, ok := key(c)
	return h.svc.repo.Parent(id, reviewID), ok
}

func key(c *gin.Context) (id uint, reviewID bson.ObjectID, ok bool) {
	if id, ok = httpx.ParseID(c, "id"); !ok {
		return
	}
	reviewID, ok = httpx.ParseObjectID(c, "review_id")
	return
}

func (h *Handler) Get(c *gin.Context) {
	id, reviewID, ok := key(c)
	if !ok {
		return
	}
	result, err := h.svc.Get(c.Request.Context(), viewer(c), id, reviewID)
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
		httpx.BindError(c, err)
		return
	}
	if req.ImageURLs != nil && !h.images.RequireOwned(c, *req.ImageURLs) {
		return
	}
	result, err := h.svc.Update(c.Request.Context(), id, reviewID, userID, &req)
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
	// admin xoá được đánh giá của bất kỳ ai (kiểm duyệt, như bài đăng); sửa vẫn chỉ người viết
	admin := middleware.IsAdminRole(c.GetString(middleware.ContextRole))
	if err := h.svc.Delete(c.Request.Context(), id, reviewID, userID, admin); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
