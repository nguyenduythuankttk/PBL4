package store

import (
	"errors"
	"net/http"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"

	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
)

// Nhận quán có sẵn: chủ quán gửi ảnh (biển hiệu, giấy phép…), SĐT, ghi chú; admin duyệt thì thành chủ quán đó.
// Mỗi người 1 yêu cầu đang chờ (unique user_id), chưa có quán; quán phải chưa có chủ.
type Claim struct {
	ClaimID   uint             `gorm:"primaryKey"`
	StoreID   uint             `gorm:"not null;index"`
	UserID    uuid.UUID        `gorm:"type:char(36);not null;uniqueIndex"`
	Phone     string           `gorm:"type:varchar(20);not null"`
	Note      string           `gorm:"type:varchar(1000);not null;default:''"`
	Images    jsonlist.Strings `gorm:"type:text"`
	CreatedAt time.Time
	Store     Store     `gorm:"constraint:OnDelete:CASCADE"`
	User      user.User `gorm:"constraint:OnDelete:CASCADE"`
}

func (Claim) TableName() string { return "store_claims" }

var ErrClaimNotFound = errors.New("claim not found")

type ClaimRequest struct {
	Phone     string   `json:"phone"      binding:"required,max=20"`
	Note      string   `json:"note"       binding:"max=1000"`
	ImageURLs []string `json:"image_urls" binding:"required,min=1,max=3,dive,url"`
}

type ClaimResponse struct {
	ClaimID      uint             `json:"claim_id"`
	StoreID      uint             `json:"store_id"`
	StoreName    string           `json:"store_name"`
	StoreAddress string           `json:"store_address"`
	UserID       uuid.UUID        `json:"user_id"`
	Username     string           `json:"username"`
	Email        string           `json:"email"`
	Phone        string           `json:"phone"`
	Note         string           `json:"note"`
	Images       jsonlist.Strings `json:"images"`
	CreatedAt    time.Time        `json:"created_at"`
}

// claims: yêu cầu kèm tên quán và người gửi, cũ nhất trước; tx mang sẵn điều kiện lọc.
func (svc *Service) claims(tx *gorm.DB) ([]ClaimResponse, error) {
	items := []ClaimResponse{}
	err := tx.Table("store_claims").
		Select("store_claims.claim_id, store_claims.store_id, stores.name AS store_name, stores.address AS store_address, " +
			"store_claims.user_id, users.user_name AS username, users.email, store_claims.phone, store_claims.note, " +
			"store_claims.images, store_claims.created_at").
		Joins("JOIN stores ON stores.store_id = store_claims.store_id").
		Joins("JOIN users ON users.user_id = store_claims.user_id").
		Order("store_claims.created_at, store_claims.claim_id").Scan(&items).Error
	return items, err
}

func (svc *Service) Claim(storeID uint, userID uuid.UUID, req *ClaimRequest) (*ClaimResponse, error) {
	if err := svc.requireFreeSeller(userID); err != nil {
		return nil, err
	}
	st, err := svc.findStore(storeID)
	if err != nil {
		return nil, err
	}
	if st.OwnerID != nil {
		return nil, ErrStoreOwned
	}
	cl := &Claim{StoreID: storeID, UserID: userID, Phone: strings.TrimSpace(req.Phone), Note: strings.TrimSpace(req.Note), Images: req.ImageURLs}
	if err := svc.repo.db.Omit(clause.Associations).Create(cl).Error; err != nil {
		if errors.Is(err, gorm.ErrDuplicatedKey) {
			return nil, ErrClaimPending
		}
		return nil, err
	}
	items, err := svc.claims(svc.repo.db.Where("store_claims.claim_id = ?", cl.ClaimID))
	if err != nil || len(items) == 0 {
		return nil, err
	}
	return &items[0], nil
}

// ApproveClaim gắn người gửi làm chủ quán; mọi yêu cầu khác nhận cùng quán bị xoá theo.
func (svc *Service) ApproveClaim(id uint) (*Response, error) {
	var storeID uint
	err := svc.repo.db.Transaction(func(tx *gorm.DB) error {
		var cl Claim
		if err := tx.Clauses(clause.Locking{Strength: "UPDATE"}).First(&cl, id).Error; err != nil {
			return err
		}
		res := tx.Model(&Store{}).Where("store_id = ? AND owner_id IS NULL", cl.StoreID).
			Updates(map[string]any{"owner_id": cl.UserID, "owner_created": false})
		if errors.Is(res.Error, gorm.ErrDuplicatedKey) { // người gửi đã có quán khác
			return ErrAlreadyOwner
		}
		if res.Error != nil {
			return res.Error
		}
		if res.RowsAffected == 0 {
			return ErrStoreOwned
		}
		storeID = cl.StoreID
		return tx.Where("store_id = ?", cl.StoreID).Delete(&Claim{}).Error
	})
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrClaimNotFound
	}
	if err != nil {
		return nil, err
	}
	return svc.GetStore(storeID)
}

// RejectClaim chỉ xoá yêu cầu; ảnh để lại trên R2 như đề nghị quán bị từ chối.
func (svc *Service) RejectClaim(id uint) error {
	res := svc.repo.db.Delete(&Claim{}, id)
	if res.Error == nil && res.RowsAffected == 0 {
		return ErrClaimNotFound
	}
	return res.Error
}

// ClaimStore: POST /stores/:id/claim (role seller), ảnh lấy từ POST /uploads
func (h *Handler) ClaimStore(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	userID, _ := middleware.UserID(c)
	var req ClaimRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		httpx.BindError(c, err)
		return
	}
	if !h.images.RequireOwned(c, req.ImageURLs) {
		return
	}
	res, err := h.svc.Claim(id, userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// ListClaims: GET /admin/store-claims, cũ nhất trước
func (h *Handler) ListClaims(c *gin.Context) {
	res, err := h.svc.claims(h.svc.repo.db)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// ApproveClaim: POST /admin/store-claims/:id/approve, trả quán đã có chủ
func (h *Handler) ApproveClaim(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	res, err := h.svc.ApproveClaim(id)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// RejectClaim: DELETE /admin/store-claims/:id
func (h *Handler) RejectClaim(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	if err := h.svc.RejectClaim(id); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}
