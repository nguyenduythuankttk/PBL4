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
	ErrInvalidSize  = errors.New("size must be S, M or L")
)

type Service struct {
	repo   *Repository
	stores *store.Reponsitory // kiểm tra quán tồn tại
	foods  *food.Reponsitory  // kiểm tra món tồn tại
}

func NewService(repo *Repository, stores *store.Reponsitory, foods *food.Reponsitory) *Service {
	return &Service{repo: repo, stores: stores, foods: foods}
}

func validSize(size SizeEnum) bool {
	return size == S || size == M || size == L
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

// Create thêm 1 món (theo size) vào menu của quán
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
	// đã có (cùng món + size) -> gorm.ErrDuplicatedKey -> handler trả 409
	if err := s.repo.Create(m); err != nil {
		return nil, err
	}
	return s.repo.FindByID(storeID, m.FoodID, m.Size)
}

func (s *Service) Get(storeID, foodID uint, size SizeEnum) (*Item, error) {
	if !validSize(size) {
		return nil, ErrInvalidSize
	}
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
		items = []Item{} // JSON trả [] thay vì null
	}
	return items, nil
}

func (s *Service) Update(storeID, foodID uint, size SizeEnum, req *UpdateRequest) (*Item, error) {
	if !validSize(size) {
		return nil, ErrInvalidSize
	}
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

func (s *Service) Delete(storeID, foodID uint, size SizeEnum) error {
	if !validSize(size) {
		return ErrInvalidSize
	}
	err := s.repo.Delete(storeID, foodID, size)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrMenuNotFound
	}
	return err
}
