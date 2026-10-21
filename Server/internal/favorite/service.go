package favorite

import (
	"errors"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"gorm.io/gorm"
)

var ErrFavoriteNotFound = errors.New("favorite not found")

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func targetError(target Target, err error) error {
	if errors.Is(err, gorm.ErrRecordNotFound) {
		if target == StoreTarget {
			return store.ErrStoreNotFound
		}
		return food.ErrFoodNotFound
	}
	return err
}

func favoriteError(err error) error {
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrFavoriteNotFound
	}
	return err
}

func (s *Service) Create(userID uuid.UUID, targetID uint, idempotent bool) (*Response, error) {
	return s.repo.Create(userID, targetID, idempotent)
}

func (s *Service) Get(userID uuid.UUID, targetID uint) (*Response, error) {
	result, err := s.repo.Find(userID, targetID)
	return result, favoriteError(err)
}

func (s *Service) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	return s.repo.List(userID, q)
}

func (s *Service) Delete(userID uuid.UUID, targetID uint) error {
	return favoriteError(s.repo.Delete(userID, targetID))
}
