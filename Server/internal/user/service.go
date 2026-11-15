package user

import (
	"errors"
	"strings"

	"github.com/google/uuid"
)

// Cùng chuỗi với lỗi đăng ký (auth) để app hiện đúng thông báo
var (
	ErrEmailTaken = errors.New("email already in use")
	ErrPhoneTaken = errors.New("phone already in use")
	// PATCH /users/me gửi email khác email hiện tại
	ErrEmailNeedsOTP = errors.New("email change requires verification")
)

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func toProfile(u *User) *Profile {
	return &Profile{
		Username:      u.UserName,
		Email:         u.Email,
		EmailVerified: u.EmailVerifiedAt != nil,
		Phone:         u.Phone,
		AvatarURL:     u.Avatar,
		Role:          u.Role,
	}
}

// ProfileOf: hồ sơ trả cho chính chủ tài khoản (module auth dùng sau khi đổi email)
func ProfileOf(u *User) *Profile { return toProfile(u) }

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
	// Email không đổi được ở đây. App/web luôn gửi lại email hiện tại khi lưu hồ sơ nên email trùng thì bỏ qua;
	// email khác thì từ chối: phải nhập OTP gửi tới email mới (POST /users/me/email/otp rồi POST /users/me/email).
	// Trước đây đổi thẳng được, ai cũng tự gán cho mình email của người khác rồi chờ người đó đăng nhập Google.
	if req.Email != nil && !strings.EqualFold(*req.Email, u.Email) {
		if taken, err := s.repo.EmailTaken(*req.Email, id); err != nil {
			return nil, err
		} else if taken {
			return nil, ErrEmailTaken
		}
		return nil, ErrEmailNeedsOTP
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
