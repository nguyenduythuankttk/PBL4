package review

import (
	"errors"
	"strings"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
	"gorm.io/gorm"
)

var (
	ErrReviewNotFound = errors.New("review not found")
	ErrEmptyUpdate    = errors.New("provide score, comment or image_urls")
)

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

func reviewError(err error) error {
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrReviewNotFound
	}
	return err
}

func cleanComment(comment *string) *string {
	if comment == nil {
		return nil
	}
	value := strings.TrimSpace(*comment)
	if value == "" {
		return nil
	}
	return &value
}

func (s *Service) Create(targetID uint, userID uuid.UUID, req *CreateRequest) (*Response, error) {
	clean := *req
	clean.Comment = cleanComment(req.Comment)
	return s.repo.Create(targetID, userID, &clean)
}

func (s *Service) Get(targetID, reviewID uint) (*Response, error) {
	if err := s.repo.ensureTarget(targetID, false); err != nil {
		return nil, targetError(s.repo.target, err)
	}
	result, err := s.repo.Find(targetID, reviewID)
	return result, reviewError(err)
}

func (s *Service) List(targetID uint, q ListQuery) (*ListResponse, error) {
	if err := s.repo.ensureTarget(targetID, false); err != nil {
		return nil, targetError(s.repo.target, err)
	}
	return s.repo.List(targetID, q)
}

func (s *Service) Update(targetID, reviewID uint, userID uuid.UUID, req *UpdateRequest) (*Response, error) {
	changes := map[string]any{}
	if req.Score != nil {
		changes["score"] = *req.Score
	}
	if req.Comment != nil {
		changes["comment"] = cleanComment(req.Comment)
	}
	if req.ImageURLs != nil {
		changes["images"] = jsonlist.Strings(*req.ImageURLs)
	}
	if len(changes) == 0 {
		return nil, ErrEmptyUpdate
	}
	result, err := s.repo.Update(targetID, reviewID, userID, changes)
	return result, reviewError(err)
}

func (s *Service) Delete(targetID, reviewID uint, userID uuid.UUID) error {
	return reviewError(s.repo.Delete(targetID, reviewID, userID))
}
