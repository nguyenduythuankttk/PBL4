package food

// Đa ngôn ngữ cho món (N2, HOP-DONG-DA-NGON-NGU.md mục 2–4): bản dịch tên / mô tả / thành phần theo từng tiếng,
// mã dị ứng (chọn ngôn ngữ cho request: lang.go). foods.name, foods.description vẫn giữ (= bản vi) cho app bản cũ.

import (
	"errors"
	"slices"
	"time"

	"gorm.io/gorm"
)

// AllergenCodes: mã dị ứng hợp lệ, theo thứ tự trả về (bảng mục 3 hợp đồng). Chữ do client dịch từ mã.
var AllergenCodes = []string{"peanut", "shellfish", "fish", "egg", "milk", "gluten", "soy", "sesame", "fish_sauce"}

var (
	ErrUnsupportedLang = errors.New("unsupported language")
	ErrInvalidAllergen = errors.New("invalid allergen code")
	ErrNameRequired    = errors.New("translation name required")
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

// ValidAllergens bỏ trùng và xếp theo AllergenCodes; mã ngoài danh sách -> ErrInvalidAllergen
func ValidAllergens(codes []string) ([]string, error) {
	out := make([]string, 0, len(codes))
	for _, code := range AllergenCodes {
		if slices.Contains(codes, code) {
			out = append(out, code)
		}
	}
	for _, code := range codes {
		if !slices.Contains(AllergenCodes, code) {
			return nil, ErrInvalidAllergen
		}
	}
	return out, nil
}

func allergenCodes(rows []FoodAllergen) []string {
	codes := make([]string, len(rows))
	for i, a := range rows {
		codes[i] = a.AllergenCode
	}
	out, _ := ValidAllergens(codes) // mã lạ trong DB (ghi tay) thì bỏ qua
	if out == nil {
		out = []string{}
	}
	return out
}

func (f *Food) translation(lang string) *FoodTranslation {
	for i := range f.Translations {
		if f.Translations[i].Lang == lang {
			return &f.Translations[i]
		}
	}
	return nil
}

// vi: bản vi; món chưa có dòng vi (tạo trước migration, chưa backfill) thì dựng từ foods.name / description
func (f *Food) vi() FoodTranslation {
	if t := f.translation(LangVI); t != nil {
		return *t
	}
	return FoodTranslation{FoodID: f.FoodID, Lang: LangVI, Name: f.Name, Description: f.Description, Reviewed: true}
}

// localized: lùi về vi theo TỪNG trường (có tên en nhưng chưa có mô tả en thì mô tả lấy vi).
// lang trả về = tiếng của tên món, client so với tiếng đang chọn để báo "chưa có bản dịch".
func (f *Food) localized(lang string) (name string, desc *string, ingredients []string, used string) {
	vi := f.vi()
	name, desc, ingredients, used = vi.Name, vi.Description, vi.Ingredients, LangVI
	if t := f.translation(lang); t != nil && lang != LangVI {
		name, used = t.Name, lang
		if t.Description != nil {
			desc = t.Description
		}
		if len(t.Ingredients) > 0 {
			ingredients = t.Ingredients
		}
	}
	if ingredients == nil {
		ingredients = []string{}
	}
	return
}

// Brief: món kèm trong kết quả quét (kiosk, app không phải gọi thêm). names đủ 3 tiếng, thiếu thì lùi vi.
type Brief struct {
	FoodID    uint              `json:"food_id"`
	Label     string            `json:"label"`
	Names     map[string]string `json:"names"`
	Allergens []string          `json:"allergens"`
}

func (f *Food) Brief() *Brief {
	names := make(map[string]string, len(Langs))
	for _, l := range Langs {
		names[l], _, _, _ = f.localized(l)
	}
	return &Brief{FoodID: f.FoodID, Label: f.Label, Names: names, Allergens: allergenCodes(f.Allergens)}
}

// BackfillVI chép foods.name / description sang food_translations (lang vi, đã duyệt) cho món chưa có bản vi.
// Chạy mỗi lần khởi động; lần 2 không thêm dòng nào (WHERE NOT EXISTS).
func BackfillVI(db *gorm.DB) error {
	return db.Exec(`INSERT INTO food_translations (food_id, lang, name, description, reviewed, updated_at)
		SELECT f.food_id, 'vi', f.name, f.description, ?, CURRENT_TIMESTAMP FROM foods f
		WHERE NOT EXISTS (SELECT 1 FROM food_translations t WHERE t.food_id = f.food_id AND t.lang = 'vi')`, true).Error
}
