package menu

import (
	"errors"

	"github.com/shopspring/decimal"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
)

var (
	ErrMenuNotFound = errors.New("menu item not found")
	ErrInvalidPrice = errors.New("price must be greater than 0")
	ErrInvalidSize  = errors.New("food is not sold in this size")
)

type Service struct {
	repo   *Repository
	stores *store.Reponsitory
	foods  *food.Reponsitory
}

func NewService(repo *Repository, stores *store.Reponsitory, foods *food.Reponsitory) *Service {
	return &Service{repo: repo, stores: stores, foods: foods}
}

func (s *Service) ensureStore(storeID uint) error {
	ok, err := s.stores.StoreExist(storeID)
	if err != nil {
		return err
	}
	if !ok {
		return store.ErrStoreNotFound
	}
	return nil
}

func (s *Service) Create(storeID uint, req *CreateRequest) (*Item, error) {
	if !req.Price.GreaterThan(decimal.Zero) {
		return nil, ErrInvalidPrice
	}
	if err := s.ensureStore(storeID); err != nil {
		return nil, err
	}
	ok, err := s.foods.FoodExist(req.FoodID)
	if err != nil {
		return nil, err
	}
	if !ok {
		return nil, food.ErrFoodNotFound
	}

	m := &Menu{
		StoreID:     storeID,
		FoodID:      req.FoodID,
		Size:        req.Size,
		Price:       req.Price,
		IsAvailable: req.IsAvailable == nil || *req.IsAvailable,
	}
	if err := s.repo.Create(m); err != nil {
		if errors.Is(err, gorm.ErrForeignKeyViolated) {
			return nil, ErrInvalidSize
		}
		return nil, err
	}
	return s.repo.FindByID(storeID, m.FoodID, m.Size)
}

func (s *Service) Get(storeID, foodID uint, size string) (*Item, error) {
	it, err := s.repo.FindByID(storeID, foodID, size)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrMenuNotFound
	}
	return it, err
}

func (s *Service) List(storeID uint) ([]Item, error) {
	if err := s.ensureStore(storeID); err != nil {
		return nil, err
	}
	items, err := s.repo.List(storeID)
	if err != nil {
		return nil, err
	}
	if items == nil {
		items = []Item{}
	}
	return items, nil
}

func (s *Service) Update(storeID, foodID uint, size string, req *UpdateRequest) (*Item, error) {
	m, err := s.repo.find(storeID, foodID, size)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrMenuNotFound
	}
	if err != nil {
		return nil, err
	}
	if req.Price != nil {
		if !req.Price.GreaterThan(decimal.Zero) {
			return nil, ErrInvalidPrice
		}
		m.Price = *req.Price
	}
	if req.IsAvailable != nil {
		m.IsAvailable = *req.IsAvailable
	}
	if err := s.repo.Update(m); err != nil {
		return nil, err
	}
	return s.repo.FindByID(storeID, foodID, size)
}

func (s *Service) Delete(storeID, foodID uint, size string) error {
	err := s.repo.Delete(storeID, foodID, size)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrMenuNotFound
	}
	return err
}
