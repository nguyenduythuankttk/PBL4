package scan

import (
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

// Create lưu scan và toàn bộ ScanResults (GORM tự insert association)
func (r *Repository) Create(s *Scan) error {
	return r.db.Create(s).Error
}

// preloadResults: "rank" là từ khoá của MySQL 8+, phải để GORM tự quote tên cột
func preloadResults(db *gorm.DB) *gorm.DB {
	return db.Preload("ScanResults", func(tx *gorm.DB) *gorm.DB {
		return tx.Order(clause.OrderByColumn{Column: clause.Column{Name: "rank"}})
	})
}

// visible lọc các scan user được xem:
//   - scan của chính user (upload từ app, hoặc ESP32 của user chụp)
//   - scan từ thiết bị được chia sẻ, chỉ tính từ lúc user tham gia
//
// Phải tự bọc ngoặc: GORM nối Where bằng AND, thiếu ngoặc thì "A OR B AND scan_id = ?" trả nhầm scan.
func visible(db *gorm.DB, userID uuid.UUID) *gorm.DB {
	return db.Where(`(scans.user_id = ? OR EXISTS (
		SELECT 1 FROM device_members dm
		WHERE dm.device_id = scans.device_id AND dm.user_id = ? AND dm.created_at <= scans.created_at))`,
		userID, userID)
}

func (r *Repository) FindVisible(id uint, userID uuid.UUID) (*Scan, error) {
	var s Scan
	if err := visible(preloadResults(r.db), userID).First(&s, id).Error; err != nil {
		return nil, err
	}
	return &s, nil
}

func (r *Repository) List(userID uuid.UUID, deviceID *uint, offset, limit int) ([]Scan, int64, error) {
	// tạo query mới mỗi lần dùng: gọi Count rồi dùng lại cùng 1 *gorm.DB cho Find sẽ bị dính điều kiện
	filter := func() *gorm.DB {
		tx := visible(r.db.Model(&Scan{}), userID)
		if deviceID != nil {
			tx = tx.Where("scans.device_id = ?", *deviceID)
		}
		return tx
	}
	var total int64
	if err := filter().Count(&total).Error; err != nil {
		return nil, 0, err
	}
	var scans []Scan
	err := preloadResults(filter()).Order("scans.created_at DESC").
		Offset(offset).Limit(limit).Find(&scans).Error
	return scans, total, err
}

func (r *Repository) Confirm(id, foodID uint) error {
	return r.db.Model(&Scan{}).Where("scan_id = ?", id).Updates(map[string]any{
		"confirmed_food_id": foodID,
		"confirmed_at":      time.Now(),
	}).Error
}

// accuracyCell: số scan theo cặp (món người dùng xác nhận, món AI đoán đứng đầu).
// Truth nil = chưa ai xác nhận; Pred nil = scan không có kết quả nào trong danh mục.
type accuracyCell struct {
	Truth   *uint
	Pred    *uint
	N       int64
	ConfSum float64
}

func (r *Repository) accuracyCells(source SourceType) ([]accuracyCell, error) {
	tx := r.db.Table("scans s").
		Select("s.confirmed_food_id AS truth, r.food_id AS pred, COUNT(*) AS n, COALESCE(SUM(r.confidence), 0) AS conf_sum").
		Joins("LEFT JOIN scan_results r ON r.scan_id = s.scan_id AND r.`rank` = 1"). // rank là từ khoá MySQL 8
		Group("s.confirmed_food_id, r.food_id")
	if source != "" {
		tx = tx.Where("s.source = ?", source)
	}
	var cells []accuracyCell
	return cells, tx.Scan(&cells).Error
}
