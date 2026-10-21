package favorite

import (
	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"
)

type Target int

const (
	StoreTarget Target = iota
	FoodTarget
)

type Repository struct {
	db     *gorm.DB
	target Target
}

func NewRepository(db *gorm.DB, target Target) *Repository {
	return &Repository{db: db, target: target}
}

func (r *Repository) model() any {
	if r.target == StoreTarget {
		return &FavoriteStore{}
	}
	return &FavoriteFood{}
}

func (r *Repository) column() string {
	if r.target == StoreTarget {
		return "store_id"
	}
	return "food_id"
}

func (r *Repository) query(userID uuid.UUID) *gorm.DB {
	return r.db.Model(r.model()).Select(r.column(), "created_at").Where("user_id = ?", userID)
}

func (r *Repository) Find(userID uuid.UUID, targetID uint) (*Response, error) {
	var result Response
	err := r.query(userID).Where(r.column()+" = ?", targetID).Take(&result).Error
	return &result, err
}

func (r *Repository) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	result := &ListResponse{Items: []Response{}, Page: q.Page, Size: q.Size}
	if err := r.query(userID).Count(&result.Total).Error; err != nil {
		return nil, err
	}
	err := r.query(userID).Order("created_at DESC, " + r.column() + " DESC").
		Offset((q.Page - 1) * q.Size).Limit(q.Size).Find(&result.Items).Error
	return result, err
}

func (r *Repository) Create(userID uuid.UUID, targetID uint, idempotent bool) (*Response, error) {
	var result *Response
	err := r.db.Transaction(func(tx *gorm.DB) error {
		var parent any = &food.Food{}
		var row any = &FavoriteFood{FoodID: targetID, UserID: userID}
		if r.target == StoreTarget {
			parent = &store.Store{}
			row = &FavoriteStore{StoreID: targetID, UserID: userID}
		}
		if err := tx.Clauses(clause.Locking{Strength: "UPDATE"}).
			Select(r.column()).First(parent, targetID).Error; err != nil {
			return targetError(r.target, err)
		}
		insert := tx.Omit(clause.Associations)
		if idempotent {
			insert = insert.Clauses(clause.OnConflict{DoNothing: true})
		}
		if err := insert.Create(row).Error; err != nil {
			return err
		}
		var err error
		result, err = NewRepository(tx, r.target).Find(userID, targetID)
		return err
	})
	return result, err
}

func (r *Repository) Delete(userID uuid.UUID, targetID uint) error {
	res := r.query(userID).Where(r.column()+" = ?", targetID).Delete(r.model())
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
