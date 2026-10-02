package auth

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"strings"
	"time"

	"github.com/golang-jwt/jwt/v5"
	"github.com/google/uuid"
	"golang.org/x/crypto/bcrypt"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/oauth"
)

// bcrypt chỉ dùng 72 byte đầu của mật khẩu (tiếng Việt có dấu tốn 2-3 byte mỗi ký tự)
const maxPasswordBytes = 72

// thời gian tối đa cho việc đổi code + lấy thông tin user từ Google/Facebook
const oauthTimeout = 10 * time.Second

var (
	ErrEmailTaken         = errors.New("email already in use")
	ErrPhoneTaken         = errors.New("phone already in use")
	ErrPasswordTooLong    = errors.New("password must be at most 72 bytes")
	ErrInvalidCredentials = errors.New("invalid email or password")
	ErrInvalidRefresh     = errors.New("invalid or expired refresh token")

	ErrUnknownProvider  = errors.New("unsupported provider")
	ErrEmailMissing     = errors.New("provider account has no email")
	ErrEmailNotVerified = errors.New("email not verified")
	ErrExchangeFailed   = errors.New("cannot exchange authorization code")
)

type Service struct {
	repo      *Repository
	users     *user.Repository // auth dùng lại repository của module user
	jwt       config.JWTConfig
	providers map[string]oauth.Provider
}

func NewService(repo *Repository, users *user.Repository, jwt config.JWTConfig, providers []oauth.Provider) *Service {
	m := make(map[string]oauth.Provider, len(providers))
	for _, p := range providers {
		m[p.Name()] = p
	}
	return &Service{repo: repo, users: users, jwt: jwt, providers: m}
}

// ================= đăng ký / đăng nhập bằng email =================

func (s *Service) Register(req *RegisterRequest) (*TokenResponse, error) {
	if len(req.Password) > maxPasswordBytes {
		return nil, ErrPasswordTooLong
	}
	taken, err := s.users.EmailTaken(req.Email, uuid.Nil)
	if err != nil {
		return nil, err
	}
	if taken {
		return nil, ErrEmailTaken
	}
	if req.Phone != nil {
		taken, err := s.users.PhoneTaken(*req.Phone, uuid.Nil)
		if err != nil {
			return nil, err
		}
		if taken {
			return nil, ErrPhoneTaken
		}
	}

	hash, err := bcrypt.GenerateFromPassword([]byte(req.Password), bcrypt.DefaultCost)
	if err != nil {
		return nil, err
	}
	passwordHash := string(hash)
	u := &user.User{
		UserName:     req.Username,
		Email:        req.Email,
		Phone:        req.Phone,
		PasswordHash: &passwordHash,
		Role:         "user",
	}
	// 2 request đăng ký cùng email cùng lúc: unique index chặn -> gorm.ErrDuplicatedKey -> 409
	if err := s.users.Create(u); err != nil {
		return nil, err
	}
	return s.issueTokens(u)
}

func (s *Service) Login(req *LoginRequest) (*TokenResponse, error) {
	u, err := s.users.FindByEmail(req.Email)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrInvalidCredentials // không nói rõ sai email hay sai mật khẩu, tránh lộ email nào đã đăng ký
	}
	if err != nil {
		return nil, err
	}
	// PasswordHash nil: tài khoản tạo bằng Google/Facebook, chưa có mật khẩu
	if u.PasswordHash == nil ||
		bcrypt.CompareHashAndPassword([]byte(*u.PasswordHash), []byte(req.Password)) != nil {
		return nil, ErrInvalidCredentials
	}
	return s.issueTokens(u)
}

// Refresh đổi refresh token cũ lấy cặp token mới; token cũ bị thu hồi (xoay vòng)
func (s *Service) Refresh(raw string) (*TokenResponse, error) {
	t, err := s.repo.ConsumeRefreshToken(hashToken(raw), time.Now())
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrInvalidRefresh
	}
	if err != nil {
		return nil, err
	}
	u, err := s.users.FindByID(t.UserID)
	if errors.Is(err, gorm.ErrRecordNotFound) { // user đã xoá tài khoản
		return nil, ErrInvalidRefresh
	}
	if err != nil {
		return nil, err
	}
	return s.issueTokens(u)
}

func (s *Service) Logout(raw string) error {
	return s.repo.RevokeRefreshToken(hashToken(raw), time.Now())
}

// ================= đăng nhập bằng Google/Facebook =================

func (s *Service) provider(name string) (oauth.Provider, error) {
	p, ok := s.providers[name]
	if !ok {
		return nil, ErrUnknownProvider
	}
	return p, nil
}

// OAuthURL trả về link trang đăng nhập của Google/Facebook
func (s *Service) OAuthURL(providerName, state, verifier string) (string, error) {
	p, err := s.provider(providerName)
	if err != nil {
		return "", err
	}
	return p.AuthCodeURL(state, verifier), nil
}

// OAuthCallback đổi code lấy token của provider, lấy thông tin user rồi cấp token của mình
func (s *Service) OAuthCallback(ctx context.Context, providerName, code, verifier string) (*TokenResponse, error) {
	p, err := s.provider(providerName)
	if err != nil {
		return nil, err
	}
	ctx, cancel := context.WithTimeout(ctx, oauthTimeout)
	defer cancel()

	tok, err := p.Exchange(ctx, code, verifier)
	if err != nil {
		return nil, fmt.Errorf("%w: %v", ErrExchangeFailed, err)
	}
	info, err := p.FetchUser(ctx, tok)
	if err != nil {
		return nil, err
	}
	if info.Email == "" {
		return nil, ErrEmailMissing
	}
	// bắt buộc: findOrCreateUser liên kết theo email, email chưa xác minh thì có thể bị chiếm tài khoản
	if !info.EmailVerified {
		return nil, ErrEmailNotVerified
	}

	u, err := s.findOrCreateUser(p.Name(), info)
	if err != nil {
		return nil, err
	}
	return s.issueTokens(u)
}

func (s *Service) findOrCreateUser(provider string, info *oauth.UserInfo) (*user.User, error) {
	// (1) đã từng đăng nhập bằng provider này
	acc, err := s.repo.FindOAuthAccount(provider, info.ProviderUserID)
	if err == nil {
		return s.users.FindByID(acc.UserID)
	}
	if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, err
	}
	acc = &OAuthAccount{Provider: provider, ProviderUserID: info.ProviderUserID}

	// (2) email đã có tài khoản (đăng ký bằng mật khẩu hoặc provider khác) -> liên kết
	u, err := s.users.FindByEmail(info.Email)
	if err == nil {
		acc.UserID = u.UserID
		// trùng nghĩa là request khác vừa liên kết xong -> coi như thành công
		if err := s.repo.CreateOAuthAccount(acc); err != nil && !errors.Is(err, gorm.ErrDuplicatedKey) {
			return nil, err
		}
		return u, nil
	}
	if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, err
	}

	// (3) người mới: tạo user không có mật khẩu
	u = &user.User{
		UserName: displayName(info),
		Email:    info.Email,
		Role:     "user",
	}
	if info.AvatarURL != "" {
		avatar := info.AvatarURL
		u.Avatar = &avatar
	}
	if err := s.repo.CreateUserWithOAuth(u, acc); err != nil {
		if !errors.Is(err, gorm.ErrDuplicatedKey) {
			return nil, err
		}
		// 2 callback chạy cùng lúc: request kia đã tạo xong -> đọc lại
		if acc, err2 := s.repo.FindOAuthAccount(provider, info.ProviderUserID); err2 == nil {
			return s.users.FindByID(acc.UserID)
		}
		// còn lại: email thuộc tài khoản đã xoá (vẫn giữ trong unique index)
		return nil, ErrEmailTaken
	}
	return u, nil
}

func displayName(info *oauth.UserInfo) string {
	if info.UserName != "" {
		return info.UserName
	}
	name, _, _ := strings.Cut(info.Email, "@")
	return name
}

// ================= cấp token =================

// issueTokens ký access token (JWT) và tạo refresh token (chuỗi ngẫu nhiên, DB chỉ lưu hash).
// Dùng chung cho đăng ký, đăng nhập email, đăng nhập Google/Facebook và refresh.
func (s *Service) issueTokens(u *user.User) (*TokenResponse, error) {
	now := time.Now()
	claims := middleware.Claims{ // cùng struct mà middleware.RequireAuth dùng để đọc
		Role: u.Role,
		RegisteredClaims: jwt.RegisteredClaims{
			Subject:   u.UserID.String(),
			IssuedAt:  jwt.NewNumericDate(now),
			ExpiresAt: jwt.NewNumericDate(now.Add(s.jwt.Access)),
		},
	}
	access, err := jwt.NewWithClaims(jwt.SigningMethodHS256, claims).SignedString([]byte(s.jwt.Secert))
	if err != nil {
		return nil, err
	}

	raw, err := randomHex(32)
	if err != nil {
		return nil, err
	}
	err = s.repo.CreateRefreshToken(&RefreshToken{
		UserID:    u.UserID,
		TokenHash: hashToken(raw),
		ExpiresAt: now.Add(s.jwt.Refesh),
	})
	if err != nil {
		return nil, err
	}

	return &TokenResponse{
		AccessToken:  access,
		RefreshToken: raw,
		TokenType:    "Bearer",
		ExpiresIn:    int64(s.jwt.Access.Seconds()),
	}, nil
}

func randomHex(n int) (string, error) {
	b := make([]byte, n)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	return hex.EncodeToString(b), nil
}

// refresh token là 256 bit ngẫu nhiên nên SHA-256 là đủ (không cần bcrypt như mật khẩu),
// và tìm được token theo hash bằng uniqueIndex
func hashToken(raw string) string {
	sum := sha256.Sum256([]byte(raw))
	return hex.EncodeToString(sum[:])
}
