package food

// Đa ngôn ngữ cho món (N2, HOP-DONG-DA-NGON-NGU.md mục 2–4): bản dịch tên / mô tả / thành phần theo từng tiếng,
// mã dị ứng, chọn ngôn ngữ cho request. foods.name, foods.description vẫn giữ (= bản vi) cho app bản cũ.

import (
	"time"

	"gorm.io/gorm"
)

// FoodTranslation: nội dung món theo 1 tiếng. Bản vi là gốc, luôn đồng bộ với foods.name / foods.description.
type FoodTranslation struct {
	FoodID      uint      `gorm:"primaryKey;autoIncrement:false"`
	Lang        string    `gorm:"type:char(2);primaryKey"`
	Name        string    `gorm:"type:varchar(255);not null"`
	Description *string   `gorm:"type:text"`
	Ingredients []string  `gorm:"type:json;serializer:json"`
	Reviewed    bool      `gorm:"not null;default:false"` // ja: người dùng duyệt rồi mới coi là xong
	UpdatedAt   time.Time `gorm:"not null"`
}

type FoodAllergen struct {
	FoodID       uint   `gorm:"primaryKey;autoIncrement:false"`
	AllergenCode string `gorm:"type:varchar(20);primaryKey"`
}

// BackfillVI chép foods.name / description sang food_translations (lang vi, đã duyệt) cho món chưa có bản vi.
// Chạy mỗi lần khởi động; lần 2 không thêm dòng nào (WHERE NOT EXISTS).
func BackfillVI(db *gorm.DB) error {
	return db.Exec(`INSERT INTO food_translations (food_id, lang, name, description, reviewed, updated_at)
		SELECT f.food_id, 'vi', f.name, f.description, ?, CURRENT_TIMESTAMP FROM foods f
		WHERE NOT EXISTS (SELECT 1 FROM food_translations t WHERE t.food_id = f.food_id AND t.lang = 'vi')`, true).Error
}
