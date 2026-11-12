package device

import (
	"strconv"
	"strings"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

func (r *Repository) Create(d *Device) error {
	return r.db.Create(d).Error
}

func (r *Repository) FindByID(id uint) (*Device, error) {
	var d Device
	if err := r.db.First(&d, id).Error; err != nil {
		return nil, err
	}
	return &d, nil
}

func (r *Repository) FindByKeyHash(hash string) (*Device, error) {
	var d Device
	if err := r.db.Where("key_hash = ?", hash).First(&d).Error; err != nil {
		return nil, err
	}
	return &d, nil
}

// FindByShareCode tìm thiết bị có mã chia sẻ còn hạn
func (r *Repository) FindByShareCode(hash string, now time.Time) (*Device, error) {
	var d Device
	err := r.db.Where("share_code_hash = ? AND share_expires_at > ?", hash, now).First(&d).Error
	if err != nil {
		return nil, err
	}
	return &d, nil
}

// ListByUser: thiết bị user sở hữu + thiết bị được chia sẻ
func (r *Repository) ListByUser(userID uuid.UUID) ([]Device, error) {
	joined := r.db.Model(&DeviceMember{}).Select("device_id").Where("user_id = ?", userID)
	var devices []Device
	err := r.db.Where("owner_id = ? OR device_id IN (?)", userID, joined).
		Order("created_at DESC").Find(&devices).Error
	return devices, err
}

// ListAll chỉ được dùng bởi API quản trị; tìm tên hoặc ID chính xác (có thể nhập #ID).
func (r *Repository) ListAll(q string, offset, limit int) ([]Device, int64, error) {
	filter := func() *gorm.DB {
		tx := r.db.Model(&Device{})
		if q = strings.TrimSpace(q); q != "" {
			if id, err := strconv.ParseUint(strings.TrimPrefix(q, "#"), 10, 64); err == nil {
				tx = tx.Where("name LIKE ? OR device_id = ?", "%"+q+"%", id)
			} else {
				tx = tx.Where("name LIKE ?", "%"+q+"%")
			}
		}
		return tx
	}
	var total int64
	if err := filter().Count(&total).Error; err != nil {
		return nil, 0, err
	}
	var items []Device
	err := filter().Order("device_id DESC").Offset(offset).Limit(limit).Find(&items).Error
	return items, total, err
}

// Không ghi đè key, mã chia sẻ hay last_seen_at khi admin sửa thông tin.
func (r *Repository) UpdateDetails(d *Device) error {
	return r.db.Model(&Device{}).Where("device_id = ?", d.DeviceID).Updates(map[string]any{
		"name": d.Name, "latitude": d.Latitude, "longitude": d.Longitude,
	}).Error
}

func (r *Repository) Delete(id uint) error {
	// device_members bị xoá theo (ON DELETE CASCADE)
	return r.db.Delete(&Device{}, id).Error
}

// SetShareCode ghi đè mã chia sẻ; truyền nil để thu hồi
func (r *Repository) SetShareCode(id uint, hash *string, expiresAt *time.Time) error {
	return r.db.Model(&Device{}).Where("device_id = ?", id).Updates(map[string]any{
		"share_code_hash":  hash,
		"share_expires_at": expiresAt,
	}).Error
}

// SetKey thay hash device key. Xoá luôn lan_ip: IP đó có thể do người giữ key cũ báo lên
// (vd trỏ app sang thiết bị khác trong mạng); ESP32 nạp key mới sẽ báo lại IP thật trong vòng 60 giây.
func (r *Repository) SetKey(id uint, keyHash string) error {
	res := r.db.Model(&Device{}).Where("device_id = ?", id).Updates(map[string]any{
		"key_hash": keyHash,
		"lan_ip":   nil,
	})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return ErrDeviceNotFound
	}
	return nil
}

func (r *Repository) Touch(id uint) error {
	return r.db.Model(&Device{}).Where("device_id = ?", id).
		UpdateColumn("last_seen_at", time.Now()).Error
}

func (r *Repository) SetLanIP(id uint, ip string) error {
	return r.db.Model(&Device{}).Where("device_id = ?", id).
		UpdateColumn("lan_ip", ip).Error
}

// ---------- thành viên ----------

func (r *Repository) IsMember(deviceID uint, userID uuid.UUID) (bool, error) {
	var n int64
	err := r.db.Model(&DeviceMember{}).
		Where("device_id = ? AND user_id = ?", deviceID, userID).Count(&n).Error
	return n > 0, err
}

// AddMember: đã là thành viên thì bỏ qua, giữ nguyên thời điểm tham gia cũ (quét lại QR không lỗi)
func (r *Repository) AddMember(m *DeviceMember) error {
	return r.db.Clauses(clause.OnConflict{DoNothing: true}).Create(m).Error
}

func (r *Repository) ListMembers(deviceID uint) ([]MemberResponse, error) {
	var items []MemberResponse
	err := r.db.Table("device_members dm").
		Select("dm.user_id, u.user_name, u.avatar, dm.created_at AS joined_at").
		Joins("JOIN users u ON u.user_id = dm.user_id AND u.deleted_at IS NULL").
		Where("dm.device_id = ?", deviceID).
		Order("dm.created_at").Scan(&items).Error
	return items, err
}

func (r *Repository) RemoveMember(deviceID uint, userID uuid.UUID) error {
	res := r.db.Where("device_id = ? AND user_id = ?", deviceID, userID).Delete(&DeviceMember{})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
