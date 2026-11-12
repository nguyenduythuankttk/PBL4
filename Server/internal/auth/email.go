package auth

import (
	"net/http"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"

	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

// Đổi email của tài khoản đang đăng nhập, 2 bước như đăng ký:
//
//	POST /users/me/email/otp {"email"}         gửi mã 6 số tới email MỚI           -> 204
//	POST /users/me/email     {"email","otp"}   đúng mã thì đổi email               -> 200 hồ sơ mới
//
// PATCH /users/me không đổi được email nữa: trước đây đổi thẳng không cần chứng minh, nên ai cũng gán được
// cho mình email của người khác rồi chờ người đó đăng nhập Google/Facebook (bị gắn vào tài khoản của kẻ đó).
// Gửi email đang dùng cũng được: nhập đúng mã thì tài khoản được đánh dấu đã xác thực email.

type ChangeEmailRequest struct {
	Email string `json:"email" binding:"required,email,max=255"`
	OTP   string `json:"otp" binding:"required,len=6,numeric"` // mã gửi qua POST /users/me/email/otp
}

// Mã gắn với cả tài khoản lẫn email: mã xin để đăng ký, hoặc mã của tài khoản khác, không dùng được ở đây.
func emailChangeKey(userID uuid.UUID, email string) string {
	return "change:" + userID.String() + ":" + strings.ToLower(email)
}

func (s *Service) SendEmailChangeOTP(userID uuid.UUID, email string) error {
	taken, err := s.users.EmailTaken(email, userID)
	if err != nil {
		return err
	}
	if taken {
		return ErrEmailTaken
	}
	key := emailChangeKey(userID, email)
	code, err := s.otps.issue(key, time.Now())
	if err != nil {
		return err
	}
	if err := sendOTPMail(s.mail, email, code); err != nil {
		s.otps.drop(key) // gửi lỗi thì cho xin lại ngay
		return err
	}
	return nil
}

func (s *Service) ChangeEmail(userID uuid.UUID, req *ChangeEmailRequest) (*user.Profile, error) {
	taken, err := s.users.EmailTaken(req.Email, userID)
	if err != nil {
		return nil, err
	}
	if taken {
		return nil, ErrEmailTaken
	}
	now := time.Now()
	if !s.otps.check(emailChangeKey(userID, req.Email), req.OTP, now) {
		return nil, ErrInvalidOTP
	}
	// tài khoản khác lấy mất email ngay sau bước kiểm tra: unique index chặn, respondError trả 409
	if err := s.users.SetEmail(userID, req.Email, now); err != nil {
		return nil, err
	}
	u, err := s.users.FindByID(userID)
	if err != nil {
		return nil, err
	}
	return user.ProfileOf(u), nil
}

// POST /users/me/email/otp
func (h *Handler) SendEmailChangeOTP(c *gin.Context) {
	userID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	var req SendOTPRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if err := h.svc.SendEmailChangeOTP(userID, req.Email); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// POST /users/me/email
func (h *Handler) ChangeEmail(c *gin.Context) {
	userID, ok := middleware.UserID(c)
	if !ok {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
		return
	}
	var req ChangeEmailRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	profile, err := h.svc.ChangeEmail(userID, &req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, profile)
}
