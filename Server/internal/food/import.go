package food

import (
	"slices"
	"strings"

	"github.com/gin-gonic/gin/binding"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"gorm.io/gorm"
)

// Import: POST /admin/foods/import, upsert theo label, chạy lại nhiều lần không nhân bản.
//   - Kiểm cả file trước; sai 1 món -> trả món đó (bad), không ghi gì.
//   - Món có sẵn, dữ liệu y hệt -> skipped. Khác -> updated: miền, chay, dị ứng lấy đúng theo file (null = chưa rõ),
//     tiếng có trong file thì ghi đè, tiếng không có trong file giữ nguyên.
//   - Label mới -> created: món size M, chưa có ảnh; ghi thêm vào errors[] để admin thêm ảnh.
//
// Cả lần nhập chạy trong 1 giao dịch.
func (svc *Service) Import(items []ImportItem) (res *ImportResponse, bad *ImportError, err error) {
	seen := make(map[string]bool, len(items))
	for i := range items {
		it := &items[i]
		it.Label = strings.TrimSpace(it.Label)
		fail := func(msg string) *ImportError { return &ImportError{Index: i, Label: it.Label, Error: msg} }
		if err := binding.Validator.ValidateStruct(it); err != nil {
			return nil, fail(httpx.BindMessage(err)), nil
		}
		if seen[it.Label] {
			return nil, fail("label already exists"), nil
		}
		seen[it.Label] = true
		if it.Allergens, err = ValidAllergens(it.Allergens); err != nil {
			return nil, fail(err.Error()), nil
		}
		for lang, tr := range it.Translations {
			if err := checkTranslation(lang, &tr); err != nil {
				return nil, fail(err.Error()), nil
			}
		}
	}

	labels := make([]string, len(items))
	for i := range items {
		labels[i] = items[i].Label
	}
	var existing []Food
	if err := svc.repo.db.Preload("Translations").Preload("Allergens").Where("label IN ?", labels).Find(&existing).Error; err != nil {
		return nil, nil, err
	}
	byLabel := make(map[string]*Food, len(existing))
	for i := range existing {
		byLabel[existing[i].Label] = &existing[i]
	}
	for i := range items {
		if _, ok := items[i].Translations[LangVI]; !ok && byLabel[items[i].Label] == nil {
			return nil, &ImportError{Index: i, Label: items[i].Label, Error: ErrNameRequired.Error()}, nil // món mới cần tên vi
		}
	}

	res = &ImportResponse{Errors: []ImportError{}}
	err = svc.repo.db.Transaction(func(tx *gorm.DB) error {
		for i := range items {
			it := &items[i]
			f := byLabel[it.Label]
			switch {
			case f == nil:
				if err := tx.Create(newImportedFood(it)).Error; err != nil {
					return err
				}
				res.Created++
				res.Errors = append(res.Errors, ImportError{Index: i, Label: it.Label, Error: "food has no image"})
			case sameAsFile(f, it):
				res.Skipped++
			default:
				if err := updateFromFile(tx, f.FoodID, it); err != nil {
					return err
				}
				res.Updated++
			}
		}
		return nil
	})
	if err != nil {
		return nil, nil, err
	}
	return res, nil, nil
}

func newImportedFood(it *ImportItem) *Food {
	vi := it.Translations[LangVI]
	f := &Food{
		Name: strings.TrimSpace(vi.Name), Label: it.Label, SearchKey: []string{}, Description: vi.Description,
		Region: it.Region, Vegetarian: it.Vegetarian,
		Variants: []FoodVariant{{SizeCode: "M"}},
	}
	for _, lang := range Langs {
		if tr, ok := it.Translations[lang]; ok {
			f.Translations = append(f.Translations, *newTranslation(0, lang, &tr))
		}
	}
	for _, code := range it.Allergens {
		f.Allergens = append(f.Allergens, FoodAllergen{AllergenCode: code})
	}
	return f
}

func updateFromFile(tx *gorm.DB, foodID uint, it *ImportItem) error {
	if err := tx.Model(&Food{}).Where("food_id = ?", foodID).
		Updates(map[string]any{"region": it.Region, "vegetarian": it.Vegetarian}).Error; err != nil {
		return err
	}
	if err := replaceAllergens(tx, foodID, it.Allergens); err != nil {
		return err
	}
	for _, lang := range Langs {
		if tr, ok := it.Translations[lang]; ok {
			if err := saveTranslation(tx, newTranslation(foodID, lang, &tr)); err != nil {
				return err
			}
		}
	}
	return nil
}

func sameAsFile(f *Food, it *ImportItem) bool {
	if !samePtr(f.Region, it.Region) || !samePtr(f.Vegetarian, it.Vegetarian) ||
		!slices.Equal(allergenCodes(f.Allergens), it.Allergens) {
		return false
	}
	for lang, tr := range it.Translations {
		t := f.translation(lang)
		if t == nil || t.Name != strings.TrimSpace(tr.Name) || !samePtr(t.Description, tr.Description) ||
			!slices.Equal(t.Ingredients, tr.Ingredients) || t.Reviewed != tr.Reviewed {
			return false
		}
	}
	return true
}

func samePtr(a, b *string) bool {
	return (a == nil && b == nil) || (a != nil && b != nil && *a == *b)
}
