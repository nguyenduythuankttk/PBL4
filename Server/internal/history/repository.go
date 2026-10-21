package history

import (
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

func (r *Repository) query(userID uuid.UUID) *gorm.DB {
	return r.db.Model(&SearchHistory{}).Where("user_id = ?", userID)
}

func (r *Repository) Create(row *SearchHistory) error {
	return r.db.Omit(clause.Associations).Create(row).Error
}

func (r *Repository) Find(userID uuid.UUID, id uint) (*Response, error) {
	var result Response
	err := r.query(userID).Where("history_id = ?", id).Take(&result).Error
	return &result, err
}

func (r *Repository) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	query := func() *gorm.DB {
		tx := r.query(userID)
		if q.Q != "" {
			tx = tx.Where("keyword LIKE ?", "%"+q.Q+"%")
		}
		return tx
	}
	result := &ListResponse{Items: []Response{}, Page: q.Page, Size: q.Size}
	if err := query().Count(&result.Total).Error; err != nil {
		return nil, err
	}
	err := query().Order("created_at DESC, history_id DESC").
		Offset((q.Page - 1) * q.Size).Limit(q.Size).Find(&result.Items).Error
	return result, err
}

func (r *Repository) Update(userID uuid.UUID, id uint, keyword string) (*Response, error) {
	var result *Response
	err := r.db.Transaction(func(tx *gorm.DB) error {
		repo := NewRepository(tx)
		var row SearchHistory
		if err := repo.query(userID).Clauses(clause.Locking{Strength: "UPDATE"}).
			Where("history_id = ?", id).Take(&row).Error; err != nil {
			return err
		}
		if err := repo.query(userID).Where("history_id = ?", id).Update("keyword", keyword).Error; err != nil {
			return err
		}
		var err error
		result, err = repo.Find(userID, id)
		return err
	})
	return result, err
}

func (r *Repository) Delete(userID uuid.UUID, id uint) error {
	res := r.query(userID).Where("history_id = ?", id).Delete(&SearchHistory{})
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}

func (r *Repository) Clear(userID uuid.UUID) error {
	return r.query(userID).Delete(&SearchHistory{}).Error
}
