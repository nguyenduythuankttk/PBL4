package store

import (
	"errors"
	"log"
	"net/http"
	"gorm.io/gorm"
	"github.com/gin-gonic/gin"
	"strconv"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)
type Handler struct{
	svc *Service
}
func NewHandler(svc *Service) (*Handler){
	return &Handler{svc: svc}
}
func parseID(c *gin.Context, name string) (uint,bool){
	id, err := strconv.ParseUint(c.Param(name),10,64)
	if err != nil || id == 0 {
		c.JSON(http.StatusBadRequest, gin.H{"error": "invalid " + name})
		return 0, false
	}
	return uint(id), true
}
func currentUserID(c *gin.Context) (uuid.UUID, bool) {
	v, ok := c.Get(middleware.ContextUserID)
	if !ok {
		return uuid.Nil, false
	}
	id, ok := v.(uuid.UUID)
	return id, ok
}
func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrStoreNotFound), errors.Is(err, ErrImageNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, gorm.ErrDuplicatedKey):
		c.JSON(http.StatusConflict, gin.H{"error": "place_id already exists"})
	default:
		log.Printf("store: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}
func(h *Handler) CreateStore(c *gin.Context) {
	var req CreateRequest
	if err:= c.ShouldBindJSON(&req); err!=nil {
		c.JSON(http.StatusBadRequest,gin.H{"error": err.Error()})
		return
	}
	res,err := h.svc.CreateStore(&req)
	if err!= nil{
		if errors.Is(err,gorm.ErrDuplicatedKey){
			c.JSON(http.StatusConflict, gin.H{"error": "place_id already exists"})
			return
		}
		log.Printf("create store: %v", err)
			c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
			return
	}

	c.JSON(http.StatusCreated, res) 
}
// GET /stores?q=&page=&size=
func (h *Handler) ListStores(c *gin.Context) {
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.ListStore(q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /stores/:id
func (h *Handler) GetStore(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.GetStore(id)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// PATCH /stores/:id  (admin)
func (h *Handler) UpdateStore(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	var req UpdateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.UpdateStore(id, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /stores/:id  (admin)
func (h *Handler) DeleteStore(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.DeleteStore(id); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// GET /stores/:id/images
func (h *Handler) ListImages(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.ListImages(id)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /stores/:id/images  (admin)
func (h *Handler) AddImages(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	uploaderID, ok := currentUserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	var req AddImagesRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.AddImages(id, uploaderID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// DELETE /stores/:id/images/:image_id  (admin)
func (h *Handler) DeleteImage(c *gin.Context) {
	id, ok := parseID(c, "id")
	if !ok {
		return
	}
	imageID, ok := parseID(c, "image_id")
	if !ok {
		return
	}
	if err := h.svc.DeleteImage(id, imageID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
