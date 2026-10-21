package history

import (
	"errors"
	"strings"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

var (
	ErrHistoryNotFound = errors.New("search history not found")
	ErrEmptyKeyword    = errors.New("keyword must not be blank")
)

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func historyError(err error) error {
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrHistoryNotFound
	}
	return err
}

func (s *Service) Create(userID uuid.UUID, req *CreateRequest) (*Response, error) {
	keyword := strings.TrimSpace(req.Keyword)
	if keyword == "" {
		return nil, ErrEmptyKeyword
	}
	row := &SearchHistory{UserID: userID, Keyword: keyword}
	if err := s.repo.Create(row); err != nil {
		return nil, err
	}
	return &Response{HistoryID: row.HistoryID, Keyword: row.Keyword, CreatedAt: row.CreatedAt}, nil
}

func (s *Service) Get(userID uuid.UUID, id uint) (*Response, error) {
	result, err := s.repo.Find(userID, id)
	return result, historyError(err)
}

func (s *Service) List(userID uuid.UUID, q ListQuery) (*ListResponse, error) {
	q.Q = strings.TrimSpace(q.Q)
	return s.repo.List(userID, q)
}

func (s *Service) Update(userID uuid.UUID, id uint, req *UpdateRequest) (*Response, error) {
	keyword := strings.TrimSpace(req.Keyword)
	if keyword == "" {
		return nil, ErrEmptyKeyword
	}
	result, err := s.repo.Update(userID, id, keyword)
	return result, historyError(err)
}

func (s *Service) Delete(userID uuid.UUID, id uint) error {
	return historyError(s.repo.Delete(userID, id))
}

func (s *Service) Clear(userID uuid.UUID) error {
	return s.repo.Clear(userID)
}
