package review

import (
	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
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
		return &ReviewStore{}
	}
	return &ReviewFood{}
}

func (r *Repository) column() string {
	if r.target == StoreTarget {
		return "store_id"
	}
	return "food_id"
}

func (r *Repository) ensureTarget(id uint, lock bool) error {
	var model any = &food.Food{}
	if r.target == StoreTarget {
		model = &store.Store{}
	}
	tx := r.db
	if lock {
		tx = tx.Clauses(clause.Locking{Strength: "UPDATE"})
	}
	return tx.Select(r.column()).First(model, id).Error
}

func (r *Repository) query(targetID uint) *gorm.DB {
	return r.db.Model(r.model()).
		Select("review_id", r.column(), "user_id", "score", "comment", "images", "created_at", "updated_at").
		Where(r.column()+" = ?", targetID)
}

func (r *Repository) Find(targetID, reviewID uint) (*Response, error) {
	var result Response
	err := r.query(targetID).Where("review_id = ?", reviewID).Take(&result).Error
	return &result, err
}

func (r *Repository) List(targetID uint, q ListQuery) (*ListResponse, error) {
	result := &ListResponse{Items: []Response{}, Page: q.Page, Size: q.Size}
	if err := r.query(targetID).Count(&result.Total).Error; err != nil {
		return nil, err
	}
	err := r.query(targetID).Order("created_at DESC, review_id DESC").
		Offset((q.Page - 1) * q.Size).Limit(q.Size).Find(&result.Items).Error
	return result, err
}

// Serialize changes on the parent row so the stored rating and count stay consistent.
func (r *Repository) write(targetID uint, action func(*Repository) error) error {
	return r.db.Transaction(func(tx *gorm.DB) error {
		repo := NewRepository(tx, r.target)
		if err := repo.ensureTarget(targetID, true); err != nil {
			return targetError(r.target, err)
		}
		if err := action(repo); err != nil {
			return err
		}
		if r.target != StoreTarget {
			return nil
		}
		var stats struct {
			Rating      float64
			RatingCount int
		}
		if err := repo.query(targetID).
			Select("COALESCE(AVG(score), 0) AS rating, COUNT(*) AS rating_count").
			Scan(&stats).Error; err != nil {
			return err
		}
		return tx.Model(&store.Store{}).Where("store_id = ?", targetID).
			Updates(map[string]any{"rating": stats.Rating, "rating_count": stats.RatingCount}).Error
	})
}

func (r *Repository) Create(targetID uint, userID uuid.UUID, req *CreateRequest) (*Response, error) {
	var result *Response
	err := r.write(targetID, func(repo *Repository) error {
		var id uint
		if r.target == StoreTarget {
			row := ReviewStore{StoreID: targetID, UserID: userID, Score: req.Score, Comment: req.Comment, Images: jsonlist.Strings(req.ImageURLs)}
			if err := repo.db.Omit(clause.Associations).Create(&row).Error; err != nil {
				return err
			}
			id = row.ReviewID
		} else {
			row := ReviewFood{FoodID: targetID, UserID: userID, Score: req.Score, Comment: req.Comment, Images: jsonlist.Strings(req.ImageURLs)}
			if err := repo.db.Omit(clause.Associations).Create(&row).Error; err != nil {
				return err
			}
			id = row.ReviewID
		}
		var err error
		result, err = repo.Find(targetID, id)
		return err
	})
	return result, err
}

func (r *Repository) Update(targetID, reviewID uint, userID uuid.UUID, changes map[string]any) (*Response, error) {
	var result *Response
	err := r.write(targetID, func(repo *Repository) error {
		var owned Response
		if err := repo.query(targetID).Where("review_id = ? AND user_id = ?", reviewID, userID).
			Take(&owned).Error; err != nil {
			return err
		}
		if err := repo.query(targetID).Where("review_id = ? AND user_id = ?", reviewID, userID).
			Updates(changes).Error; err != nil {
			return err
		}
		var err error
		result, err = repo.Find(targetID, reviewID)
		return err
	})
	return result, err
}

func (r *Repository) Delete(targetID, reviewID uint, userID uuid.UUID) error {
	return r.write(targetID, func(repo *Repository) error {
		res := repo.query(targetID).Where("review_id = ? AND user_id = ?", reviewID, userID).
			Delete(repo.model())
		if res.Error != nil {
			return res.Error
		}
		if res.RowsAffected == 0 {
			return gorm.ErrRecordNotFound
		}
		return nil
	})
}
