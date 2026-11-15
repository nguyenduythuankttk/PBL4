package device

import (
	"errors"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
)

const (
	KeyHeader       = "X-Device-Key" // header ESP32 gửi kèm mỗi request
	ContextDeviceID = "deviceID"
)

type Handler struct {
	svc *Service
}

func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

func currentUser(c *gin.Context) (uuid.UUID, bool) {
	id, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
	}
	return id, ok
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrDeviceNotFound), errors.Is(err, ErrMemberNotFound):
		c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
	case errors.Is(err, ErrNotOwner):
		c.JSON(http.StatusForbidden, gin.H{"error": err.Error()})
	case errors.Is(err, ErrInvalidKey):
		c.JSON(http.StatusUnauthorized, gin.H{"error": err.Error()})
	case errors.Is(err, ErrInvalidShareCode), errors.Is(err, ErrOwnerCannotLeave), errors.Is(err, ErrInvalidDetails), errors.Is(err, ErrInvalidLocation),
		errors.Is(err, ErrInvalidLanIP):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	default:
		log.Printf("device: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}

// RequireKey xác thực ESP32 bằng header X-Device-Key, rồi gắn chủ thiết bị + device id vào context.
// Handler phía sau đọc user như request từ app; scan từ ESP32 thuộc về chủ thiết bị.
// Nằm ở package device chứ không phải middleware để tránh import vòng.
func RequireKey(svc *Service) gin.HandlerFunc {
	return func(c *gin.Context) {
		d, err := svc.Authenticate(c.GetHeader(KeyHeader))
		if err != nil {
			respondError(c, err)
			c.Abort()
			return
		}
		c.Set(middleware.ContextUserID, d.OwnerID)
		c.Set(ContextDeviceID, d.DeviceID)
		c.Next()
	}
}

// CurrentDeviceID đọc device id do RequireKey gắn vào (dùng ở module scan)
func CurrentDeviceID(c *gin.Context) uint {
	return c.GetUint(ContextDeviceID)
}

// POST /devices/heartbeat (X-Device-Key): ESP32 báo IP trong mạng LAN, gọi lúc khởi động và mỗi 60 giây
func (h *Handler) Heartbeat(c *gin.Context) {
	var req HeartbeatRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if err := h.svc.Heartbeat(CurrentDeviceID(c), req.IP); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /devices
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
	res, err := h.svc.Create(userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// GET /devices
func (h *Handler) List(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	res, err := h.svc.List(userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /devices/:id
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

// DELETE /devices/:id  (chủ thiết bị)
func (h *Handler) Delete(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.Delete(id, userID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /devices/:id/rotate-key  (chủ thiết bị) → device key mới, key cũ hết hiệu lực. Key chỉ hiện 1 lần.
func (h *Handler) RotateKey(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.RotateKey(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /devices/:id/share  (chủ thiết bị) → tạo QR
func (h *Handler) Share(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Share(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /devices/:id/share  (chủ thiết bị) → huỷ QR
func (h *Handler) RevokeShare(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.RevokeShare(id, userID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /devices/join  → quét QR
func (h *Handler) Join(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	var req JoinRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Join(userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// GET /devices/:id/members
func (h *Handler) Members(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.Members(id, userID)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// DELETE /devices/:id/members/:user_id  → chủ xoá thành viên, hoặc thành viên tự rời
func (h *Handler) RemoveMember(c *gin.Context) {
	userID, ok := currentUser(c)
	if !ok {
		return
	}
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	memberID, err := uuid.Parse(c.Param("user_id"))
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "invalid user_id"})
		return
	}
	if err := h.svc.RemoveMember(id, userID, memberID); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
