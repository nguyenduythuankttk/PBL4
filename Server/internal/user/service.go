package user

import "github.com/google/uuid"

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func toProfile(u *User) *Profile {
	return &Profile{
		Username:  u.UserName,
		Email:     u.Email,
		Phone:     u.Phone,
		AvatarURL: u.Avatar,
		Role:      u.Role,
	}
}

func (s *Service) GetProfile(id uuid.UUID) (*Profile, error) {
	u, err := s.repo.FindByID(id)
	if err != nil {
		return nil, err
	}
	return toProfile(u), nil
}

func (s *Service) GetPublicProfile(id uuid.UUID) (*PublicProfile, error) {
	u, err := s.repo.FindByID(id)
	if err != nil {
		return nil, err
	}
	return &PublicProfile{Username: u.UserName, AvatarURL: u.Avatar}, nil
}

func (s *Service) UpdateMe(id uuid.UUID, req UpdateRequest) (*Profile, error) {
	u, err := s.repo.FindByID(id)
	if err != nil {
		return nil, err
	}
	if req.Username != nil {
		u.UserName = *req.Username
	}
	if req.Email != nil {
		u.Email = *req.Email
	}
	if req.Phone != nil {
		u.Phone = req.Phone
	}
	if req.AvatarURL != nil {
		u.Avatar = req.AvatarURL
	}

	if err := s.repo.Update(u); err != nil {
		return nil, err
	}
	return toProfile(u), nil
}

func (s *Service) DeleteMe(id uuid.UUID) error {
	return s.repo.Delete(id)
}
