package favorite

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"gorm.io/gorm"
)

type Handler struct {
	svc *Service
}

func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrFavoriteNotFound), errors.Is(err, store.ErrStoreNotFound), errors.Is(err, food.ErrFoodNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, gorm.ErrDuplicatedKey):
		c.JSON(http.StatusConflict, gin.H{"error": "item is already in favorites"})
	default:
		log.Printf("favorite: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

func currentUser(c *gin.Context) (uuid.UUID, bool) {
	id, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
	}
	return id, ok
}

func (h *Handler) Create(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	var req CreateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	id, other := req.FoodID, req.StoreID
	if h.svc.repo.target == StoreTarget {
		id, other = req.StoreID, req.FoodID
	}
	if id == nil || other != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "provide only " + h.svc.repo.column()})
		return
	}
	result, err := h.svc.Create(userID, *id, false)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, result)
}

func (h *Handler) Put(c *gin.Context) {
	userID, id, ok := key(c)
	if !ok {
		return
	}
	result, err := h.svc.Create(userID, id, true)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func (h *Handler) List(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	result, err := h.svc.List(userID, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func key(c *gin.Context) (userID uuid.UUID, id uint, ok bool) {
	if userID, ok = currentUser(c); !ok {
		return
	}
	id, ok = httpx.ParseID(c, "id")
	return
}

func (h *Handler) Get(c *gin.Context) {
	userID, id, ok := key(c)
	if !ok {
		return
	}
	result, err := h.svc.Get(userID, id)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func (h *Handler) Delete(c *gin.Context) {
	userID, id, ok := key(c)
	if !ok {
		return
	}
	if err := h.svc.Delete(userID, id); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
