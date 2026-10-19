package menu

import (
	"gorm.io/gorm"
	"gorm.io/gorm/clause"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

const whereKey = "store_id = ? AND food_id = ? AND size = ?"

func (r *Repository) items() *gorm.DB {
	return r.db.Table("menus AS m").
		Select("m.food_id, f.name AS food_name, m.size, m.price, m.is_available").
		Joins("JOIN foods f ON f.food_id = m.food_id")
}

func (r *Repository) Create(m *Menu) error {
	return r.db.Omit(clause.Associations).Create(m).Error
}

func (r *Repository) FindByID(storeID, foodID uint, size string) (*Item, error) {
	var it Item
	err := r.items().Where("m.store_id = ? AND m.food_id = ? AND m.size = ?", storeID, foodID, size).Take(&it).Error
	if err != nil {
		return nil, err
	}
	return &it, nil
}

func (r *Repository) find(storeID, foodID uint, size string) (*Menu, error) {
	var m Menu
	if err := r.db.Where(whereKey, storeID, foodID, size).First(&m).Error; err != nil {
		return nil, err
	}
	return &m, nil
}

func (r *Repository) List(storeID uint) ([]Item, error) {
	var items []Item
	err := r.items().Joins("JOIN sizes s ON s.code = m.size").Where("m.store_id = ?", storeID).
		Order("f.name, s.sort_order").Scan(&items).Error
	return items, err
}

func (r *Repository) Update(m *Menu) error {
	return r.db.Omit(clause.Associations).Save(m).Error
}

func (r *Repository) Delete(storeID, foodID uint, size string) error {
	res := r.db.Where(whereKey, storeID, foodID, size).Delete(&Menu{})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}

func DeleteOrphans(db *gorm.DB) (int64, error) {
	m := db.Migrator()
	if !m.HasTable(&Menu{}) {
		return 0, nil
	}
	var deleted int64
	for _, ref := range []struct{ field, column, table string }{
		{"Store", "store_id", "stores"},
		{"Food", "food_id", "foods"},
	} {
		if m.HasConstraint(&Menu{}, ref.field) {
			continue
		}
		res := db.Exec("DELETE FROM menus WHERE " + ref.column + " NOT IN (SELECT " + ref.column + " FROM " + ref.table + ")")
		if res.Error != nil {
			return deleted, res.Error
		}
		deleted += res.RowsAffected
	}
	return deleted, nil
}

func BackfillVariants(db *gorm.DB) error {
	m := db.Migrator()
	if !m.HasTable(&Menu{}) || m.HasConstraint(&Menu{}, "Variant") {
		return nil
	}
	return db.Exec("INSERT IGNORE INTO food_variants (food_id, size) SELECT DISTINCT food_id, size FROM menus").Error
}
