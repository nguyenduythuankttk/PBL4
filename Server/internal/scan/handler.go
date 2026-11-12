package scan

import (
	"encoding/json"
	"errors"
	"io"
	"log"
	"mime/multipart"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/internal/device"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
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
	case errors.Is(err, ErrUnknownLabel):
		c.JSON(http.StatusUnprocessableEntity, gin.H{"error": err.Error()})
	default:
		log.Printf("scan: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

func tooLarge(c *gin.Context) {
	c.JSON(http.StatusRequestEntityTooLarge, gin.H{"error": "image too large (max 5MB)"})
}

// store tải ảnh lên R2 rồi lưu scan; lưu lỗi thì xoá ảnh vừa tải để không mồ côi trên R2
func (h *Handler) store(c *gin.Context, in CreateInput, save func(CreateInput) (*Response, error)) {
	url, ok := h.images.PutBytes(c, in.Image)
	if !ok {
		return
	}
	in.ImageURL = url
	res, err := save(in)
	if err != nil {
		h.images.Discard(c, []string{url})
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// readImage đọc file ảnh trong form multipart (tối đa 5 MB)
func readImage(c *gin.Context, fh *multipart.FileHeader) ([]byte, bool) {
	if fh.Size > MaxImageSize {
		tooLarge(c)
		return nil, false
	}
	f, err := fh.Open()
	if err != nil {
		respondError(c, err)
		return nil, false
	}
	defer f.Close()
	data, err := io.ReadAll(f)
	if err != nil {
		respondError(c, err)
		return nil, false
	}
	return data, true
}

// POST /scans  (app upload ảnh, multipart/form-data): Go gửi ảnh sang AI rồi lưu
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
	data, ok := readImage(c, form.Image)
	if !ok {
		return
	}
	in := CreateInput{UserID: userID, Source: UPLOAD, Image: data, Latitude: form.Lat, Longitude: form.Lng}
	h.store(c, in, func(in CreateInput) (*Response, error) { return h.svc.Create(c.Request.Context(), in) })
}

// POST /devices/recognitions  (demo_web.py, header X-Device-Key của camera, multipart: image + predictions)
// AI đã chốt món trên luồng video ESP32 nên chỉ lưu, không gọi AI lại.
func (h *Handler) Recognize(c *gin.Context) {
	userID, ok := currentUser(c) // chủ thiết bị, do device.RequireKey gắn vào
	if !ok {
		return
	}
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, MaxImageSize+64<<10)
	var form RecognitionForm
	if err := c.ShouldBind(&form); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	var preds []aiclient.Prediction
	if json.Unmarshal([]byte(form.Predictions), &preds) != nil || !validPredictions(preds) {
		c.JSON(http.StatusBadRequest, gin.H{"error": "predictions must be a JSON array of 1-10 {label, confidence 0-1}"})
		return
	}
	data, ok := readImage(c, form.Image)
	if !ok {
		return
	}
	deviceID := device.CurrentDeviceID(c)
	in := CreateInput{UserID: userID, DeviceID: &deviceID, Source: ESP32, Image: data}
	h.store(c, in, func(in CreateInput) (*Response, error) { return h.svc.Record(in, preds) })
}

func validPredictions(preds []aiclient.Prediction) bool {
	if len(preds) == 0 || len(preds) > 10 {
		return false
	}
	for _, p := range preds {
		if p.Label == "" || p.Confidence < 0 || p.Confidence > 1 {
			return false
		}
	}
	return true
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

// GET /admin/scans/accuracy?source=  (web admin: độ chính xác AI từng món, theo xác nhận của người dùng)
func (h *Handler) Accuracy(c *gin.Context) {
	var q AccuracyQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Accuracy(q.Source)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}
