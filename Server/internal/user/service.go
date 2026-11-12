package user

import (
	"errors"
	"strings"

	"github.com/google/uuid"
)

var (
	ErrPhoneTaken = errors.New("phone already in use") // cùng chuỗi với lỗi đăng ký (auth) để app hiện đúng thông báo
	// Email chỉ được xác thực lúc đăng ký (OTP) hoặc qua Google/Facebook. Cho đổi tự do thì kẻ xấu đổi email
	// tài khoản mình thành email nạn nhân, nạn nhân đăng nhập Google sẽ bị gắn vào tài khoản kẻ xấu.
	ErrEmailLocked = errors.New("email cannot be changed")
)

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
	// app và web gửi lại email hiện tại mỗi lần lưu hồ sơ: chỉ chặn khi email khác đi
	if req.Email != nil && !strings.EqualFold(strings.TrimSpace(*req.Email), u.Email) {
		return nil, ErrEmailLocked
	}
	if req.Phone != nil {
		if taken, err := s.repo.PhoneTaken(*req.Phone, id); err != nil {
			return nil, err
		} else if taken {
			return nil, ErrPhoneTaken
		}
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
