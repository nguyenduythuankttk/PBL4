package auth

import (
	"time"

	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// ---------- refresh token ----------

func (r *Repository) CreateRefreshToken(t *RefreshToken) error {
	return r.db.Create(t).Error
}

// ConsumeRefreshToken lấy token còn hiệu lực rồi thu hồi luôn, trong 1 transaction.
// Mỗi refresh token chỉ dùng được đúng 1 lần, kể cả khi 2 request gửi cùng lúc.
func (r *Repository) ConsumeRefreshToken(hash string, now time.Time) (*RefreshToken, error) {
	var t RefreshToken
	err := r.db.Transaction(func(tx *gorm.DB) error {
		err := tx.Where("token_hash = ? AND revoked_at IS NULL AND expires_at > ?", hash, now).First(&t).Error
		if err != nil {
			return err
		}
		// điều kiện revoked_at IS NULL: request kia đã thu hồi trước thì câu này không sửa dòng nào
		res := tx.Model(&t).Where("revoked_at IS NULL").Update("revoked_at", now)
		if res.Error != nil {
			return res.Error
		}
		if res.RowsAffected == 0 {
			return gorm.ErrRecordNotFound
		}
		return nil
	})
	if err != nil {
		return nil, err
	}
	return &t, nil
}

// RevokeRefreshToken: token không tồn tại hoặc đã thu hồi thì không làm gì (logout idempotent)
func (r *Repository) RevokeRefreshToken(hash string, now time.Time) error {
	return r.db.Model(&RefreshToken{}).
		Where("token_hash = ? AND revoked_at IS NULL", hash).
		Update("revoked_at", now).Error
}

// ---------- đăng nhập Google/Facebook ----------

func (r *Repository) FindOAuthAccount(provider, providerUserID string) (*OAuthAccount, error) {
	var acc OAuthAccount
	err := r.db.Where("provider = ? AND provider_user_id = ?", provider, providerUserID).First(&acc).Error
	if err != nil {
		return nil, err
	}
	return &acc, nil
}

// Trùng (provider, provider_user_id) -> gorm.ErrDuplicatedKey (main.go bật TranslateError)
func (r *Repository) CreateOAuthAccount(acc *OAuthAccount) error {
	return r.db.Create(acc).Error
}

// Tạo user mới và liên kết OAuth trong 1 transaction: không bao giờ có user thiếu liên kết
func (r *Repository) CreateUserWithOAuth(u *user.User, acc *OAuthAccount) error {
	return r.db.Transaction(func(tx *gorm.DB) error {
		if err := tx.Create(u).Error; err != nil {
			return err
		}
		acc.UserID = u.UserID // BeforeCreate của User đã sinh UUID
		return tx.Create(acc).Error
	})
}
