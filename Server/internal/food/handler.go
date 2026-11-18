package food

import (
	"encoding/json"
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

type Handler struct {
	svc    *Service
	images *upload.Uploader
}

func NewHandler(svc *Service, images *upload.Uploader) *Handler {
	return &Handler{svc: svc, images: images}
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrFoodNotFound), errors.Is(err, ErrImageNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrUnknownSize), errors.Is(err, ErrLastImage),
		errors.Is(err, ErrUnsupportedLang), errors.Is(err, ErrInvalidAllergen), errors.Is(err, ErrNameRequired):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	case errors.Is(err, gorm.ErrDuplicatedKey):
		c.JSON(http.StatusConflict, gin.H{"error": "label already exists"})
	default:
		log.Printf("food: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

func (h *Handler) GetFood(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	lang := PickLang(c)
	res, err := h.svc.GetFood(id, lang)
	if err != nil {
		respondError(c, err)
		return
	}
	c.Header("Content-Language", ContentLanguage(lang, *res))
	c.JSON(http.StatusOK, res)
}

func (h *Handler) ListFoods(c *gin.Context) {
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	lang := PickLang(c)
	result, err := h.svc.ListFoods(q, lang)
	if err != nil {
		respondError(c, err)
		return
	}
	c.Header("Content-Language", ContentLanguage(lang, result.Items...))
	c.JSON(http.StatusOK, result)
}

func (h *Handler) ListSizes(c *gin.Context) {
	res, err := h.svc.ListSizes()
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

func (h *Handler) CreateFood(c *gin.Context) {
	var req CreateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.CreateFood(&req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

func (h *Handler) UpdateFood(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var req UpdateRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.UpdateFood(id, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

func (h *Handler) DeleteFood(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.DeleteFood(id); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

func (h *Handler) ListImages(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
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

func (h *Handler) AddPicture(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	uploaderID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	// JSON {"url"} hoặc multipart field "image": server tự đẩy lên R2 rồi lưu link
	var req AddPictureRequest
	var uploaded []string
	if upload.IsMultipart(c) {
		if uploaded, ok = h.images.Images(c, 1); !ok {
			return
		}
		req.URL = uploaded[0]
	} else if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.AddPicture(id, uploaderID, &req)
	if err != nil {
		h.images.Discard(c, uploaded)
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

func (h *Handler) DeleteImage(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	imageID, ok := httpx.ParseID(c, "image_id")
	if !ok {
		return
	}
	if err := h.svc.DeleteImage(id, imageID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// PUT /admin/foods/:id/translations/:lang
func (h *Handler) SaveTranslation(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var req TranslationRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.SaveTranslation(id, c.Param("lang"), &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// PUT /admin/foods/:id/allergens
func (h *Handler) SetAllergens(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var req AllergensRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.SetAllergens(id, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /admin/foods/import  (body = mảng món của i18n/build/foods_import.json)
// Kiểm cả file trước: sai 1 món thì 400 kèm index + label, không ghi gì.
func (h *Handler) Import(c *gin.Context) {
	// không dùng ShouldBindJSON: gin kiểm cả mảng và gộp lỗi mất số thứ tự món; Import tự kiểm từng món
	var items []ImportItem
	if err := json.NewDecoder(http.MaxBytesReader(c.Writer, c.Request.Body, 4<<20)).Decode(&items); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, bad, err := h.svc.Import(items)
	if bad != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": bad.Error, "index": bad.Index, "label": bad.Label})
		return
	}
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}
