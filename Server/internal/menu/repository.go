package menu

import "gorm.io/gorm"

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// khoá chính gồm 3 cột nên mọi truy vấn 1 dòng đều cần đủ store_id, food_id, size
const whereKey = "store_id = ? AND food_id = ? AND size = ?"

// items: menu JOIN foods để có tên món. Mỗi lần gọi tạo query mới.
func (r *Repository) items() *gorm.DB {
	return r.db.Table("menus AS m").
		Select("m.food_id, f.name AS food_name, m.size, m.price, m.is_available").
		Joins("JOIN foods f ON f.food_id = m.food_id")
}

// Trùng (store, món, size) -> gorm.ErrDuplicatedKey
func (r *Repository) Create(m *Menu) error {
	return r.db.Create(m).Error
}

func (r *Repository) FindByID(storeID, foodID uint, size SizeEnum) (*Item, error) {
	var it Item
	err := r.items().Where("m.store_id = ? AND m.food_id = ? AND m.size = ?", storeID, foodID, size).Take(&it).Error
	if err != nil {
		return nil, err
	}
	return &it, nil
}

// find lấy nguyên dòng menus (không JOIN) để sửa rồi Save
func (r *Repository) find(storeID, foodID uint, size SizeEnum) (*Menu, error) {
	var m Menu
	if err := r.db.Where(whereKey, storeID, foodID, size).First(&m).Error; err != nil {
		return nil, err
	}
	return &m, nil
}

// List: toàn bộ menu của quán (thường ít dòng nên không phân trang), size theo thứ tự S, M, L
func (r *Repository) List(storeID uint) ([]Item, error) {
	var items []Item
	err := r.items().Where("m.store_id = ?", storeID).
		Order("f.name, FIELD(m.size, 'S', 'M', 'L')").Scan(&items).Error
	return items, err
}

func (r *Repository) Update(m *Menu) error {
	return r.db.Save(m).Error
}

func (r *Repository) Delete(storeID, foodID uint, size SizeEnum) error {
	res := r.db.Where(whereKey, storeID, foodID, size).Delete(&Menu{})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
