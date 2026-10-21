package scan

import (
	"errors"
	"io"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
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

// currentUser đọc user id do RequireAuth (app) hoặc device.RequireKey (ESP32) gắn vào
func currentUser(c *gin.Context) (uuid.UUID, bool) {
	id, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
	}
	return id, ok
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrScanNotFound), errors.Is(err, food.ErrFoodNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrAIUnavailable):
		c.JSON(http.StatusBadGateway, gin.H{"error": err.Error()})
	default:
		log.Printf("scan: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

func tooLarge(c *gin.Context) {
	c.JSON(http.StatusRequestEntityTooLarge, gin.H{"error": "image too large (max 5MB)"})
}

// create tải ảnh lên R2 rồi nhận diện + lưu; lưu lỗi thì xoá ảnh vừa tải để không mồ côi trên R2
func (h *Handler) create(c *gin.Context, in CreateInput) {
	url, ok := h.images.PutBytes(c, in.Image)
	if !ok {
		return
	}
	in.ImageURL = url
	res, err := h.svc.Create(c.Request.Context(), in)
	if err != nil {
		h.images.Discard(c, []string{url})
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// POST /scans  (app upload ảnh, multipart/form-data)
func (h *Handler) Upload(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	// chừa 64KB cho lat, lng và phần header multipart
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, MaxImageSize+64<<10)
	var form UploadForm
	if err := c.ShouldBind(&form); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if form.Image.Size > MaxImageSize {
		tooLarge(c)
		return
	}
	f, err := form.Image.Open()
	if err != nil {
		respondError(c, err)
		return
	}
	defer f.Close()
	data, err := io.ReadAll(f)
	if err != nil {
		respondError(c, err)
		return
	}
	h.create(c, CreateInput{
		UserID:    userID,
		Source:    UPLOAD,
		Image:     data,
		Latitude:  form.Lat,
		Longitude: form.Lng,
	})
}

// POST /devices/scans  (ESP32 gửi ảnh JPEG thô trong body, header X-Device-Key)
func (h *Handler) UploadFromDevice(c *gin.Context) {
	userID, ok := currentUser(c) // chủ thiết bị, do device.RequireKey gắn vào
	if !ok {
		return
	}
	var q DeviceQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	data, err := io.ReadAll(http.MaxBytesReader(c.Writer, c.Request.Body, MaxImageSize))
	var maxErr *http.MaxBytesError
	if errors.As(err, &maxErr) {
		tooLarge(c)
		return
	}
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "cannot read image"})
		return
	}
	deviceID := device.CurrentDeviceID(c)
	h.create(c, CreateInput{
		UserID:    userID,
		DeviceID:  &deviceID,
		Source:    ESP32,
		Image:     data,
		Latitude:  q.Lat,
		Longitude: q.Lng,
	})
}

// GET /scans?page=&size=&device_id=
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
	res, err := h.svc.List(userID, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /scans/:id
func (h *Handler) Get(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Get(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /scans/:id/confirm
func (h *Handler) Confirm(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	var req ConfirmRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Confirm(id, userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}
