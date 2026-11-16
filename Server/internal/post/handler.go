package post

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"go.mongodb.org/mongo-driver/v2/bson"
)

// ponytail: như đánh giá, không xoá ảnh trên R2 khi xoá bài/bình luận vì chưa biết ai tải ảnh nào
type Handler struct {
	svc    *Service
	images *upload.Uploader
}

func NewHandler(svc *Service, images *upload.Uploader) *Handler {
	return &Handler{svc: svc, images: images}
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrPostNotFound), errors.Is(err, ErrCommentNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrEmptyComment):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	default:
		log.Printf("post: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

// viewer: user_id khi request có token (OptionalAuth), "" với khách
func viewer(c *gin.Context) string {
	if id, ok := middleware.UserID(c); ok {
		return id.String()
	}
	return ""
}

// me: user_id trên các route bắt buộc đăng nhập, thiếu thì đã ghi 401
func me(c *gin.Context) (string, bool) {
	id, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
	}
	return id.String(), ok
}

// admin xoá được bài và bình luận của bất kỳ ai (kiểm duyệt); sửa vẫn chỉ chủ bài/bình luận
func admin(c *gin.Context) bool {
	return c.GetString(middleware.ContextRole) == "admin"
}

func bindList(c *gin.Context) (ListQuery, bool) {
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return q, false
	}
	return q, true
}

func bindJSON(c *gin.Context, req any) bool {
	if err := c.ShouldBindJSON(req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return false
	}
	return true
}

func reply(c *gin.Context, status int, result any, err error) {
	if err != nil {
		respondError(c, err)
		return
	}
	if result == nil {
		c.Status(status)
		return
	}
	c.JSON(status, result)
}

func (h *Handler) List(c *gin.Context) {
	if q, ok := bindList(c); ok {
		result, err := h.svc.List(c.Request.Context(), viewer(c), q)
		reply(c, http.StatusOK, result, err)
	}
}

func (h *Handler) Get(c *gin.Context) {
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		result, err := h.svc.Get(c.Request.Context(), viewer(c), id)
		reply(c, http.StatusOK, result, err)
	}
}

func (h *Handler) Create(c *gin.Context) {
	userID, ok := me(c)
	var req CreateRequest
	if !ok || !bindJSON(c, &req) || !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	result, err := h.svc.Create(c.Request.Context(), userID, &req)
	reply(c, http.StatusCreated, result, err)
}

// Update: PUT /posts/:post_id, body như tạo bài (gửi lại cả caption lẫn image_urls)
func (h *Handler) Update(c *gin.Context) {
	userID, ok := me(c)
	var req CreateRequest
	if !ok || !bindJSON(c, &req) || !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		result, err := h.svc.Update(c.Request.Context(), userID, id, &req)
		reply(c, http.StatusOK, result, err)
	}
}

func (h *Handler) Delete(c *gin.Context) {
	userID, ok := me(c)
	if !ok {
		return
	}
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		reply(c, http.StatusNoContent, nil, h.svc.Delete(c.Request.Context(), userID, admin(c), id))
	}
}

// React: PUT /posts/:post_id/reaction {"type":"love"}, đổi loại thì gọi lại; trả bài sau khi cập nhật
func (h *Handler) React(c *gin.Context) {
	userID, ok := me(c)
	var req ReactRequest
	if !ok || !bindJSON(c, &req) {
		return
	}
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		result, err := h.svc.React(c.Request.Context(), userID, id, req.Type)
		reply(c, http.StatusOK, result, err)
	}
}

// Unreact: DELETE /posts/:post_id/reaction, chưa thả react vẫn trả 204
func (h *Handler) Unreact(c *gin.Context) {
	userID, ok := me(c)
	if !ok {
		return
	}
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		_, err := h.svc.React(c.Request.Context(), userID, id, "")
		reply(c, http.StatusNoContent, nil, err)
	}
}

func (h *Handler) Comments(c *gin.Context) {
	id, ok := httpx.ParseObjectID(c, "post_id")
	if !ok {
		return
	}
	if q, ok := bindList(c); ok {
		result, err := h.svc.Comments(c.Request.Context(), viewer(c), id, q)
		reply(c, http.StatusOK, result, err)
	}
}

func (h *Handler) AddComment(c *gin.Context) {
	userID, ok := me(c)
	var req CommentRequest
	if !ok || !bindJSON(c, &req) || !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	if id, ok := httpx.ParseObjectID(c, "post_id"); ok {
		result, err := h.svc.AddComment(c.Request.Context(), userID, id, &req)
		reply(c, http.StatusCreated, result, err)
	}
}

func commentKey(c *gin.Context) (postID, commentID bson.ObjectID, ok bool) {
	if postID, ok = httpx.ParseObjectID(c, "post_id"); !ok {
		return
	}
	commentID, ok = httpx.ParseObjectID(c, "comment_id")
	return
}

func (h *Handler) UpdateComment(c *gin.Context) {
	userID, ok := me(c)
	var req CommentRequest
	if !ok || !bindJSON(c, &req) || !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	if postID, commentID, ok := commentKey(c); ok {
		result, err := h.svc.UpdateComment(c.Request.Context(), userID, postID, commentID, &req)
		reply(c, http.StatusOK, result, err)
	}
}

// CommentParent: bình luận trong URL, cho route react + trả lời dùng chung (Replies)
func (h *Handler) CommentParent(c *gin.Context) (Parent, bool) {
	postID, commentID, ok := commentKey(c)
	return h.svc.repo.CommentParent(postID, commentID), ok
}

func (h *Handler) DeleteComment(c *gin.Context) {
	userID, ok := me(c)
	if !ok {
		return
	}
	if postID, commentID, ok := commentKey(c); ok {
		reply(c, http.StatusNoContent, nil, h.svc.DeleteComment(c.Request.Context(), userID, admin(c), postID, commentID))
	}
}
