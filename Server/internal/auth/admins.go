package auth

import (
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

// Tài khoản quản trị, chỉ superadmin gọi (routes/auth.go): xem danh sách và thêm admin.
// Admin đăng nhập trang quản trị bằng email + mật khẩu superadmin đặt, rồi tự đổi mật khẩu ở Hồ sơ.

type CreateAdminRequest struct {
	Username string `json:"username" binding:"required,min=3,max=255"`
	Email    string `json:"email" binding:"required,email,max=255"`
	Password string `json:"password" binding:"required,min=6"`
}

type AdminResponse struct {
	UserID    uuid.UUID `json:"user_id"`
	Username  string    `json:"username"`
	Email     string    `json:"email"`
	Role      string    `json:"role"` // superadmin | admin
	CreatedAt time.Time `json:"created_at"`
}

func adminResponse(u *user.User) AdminResponse {
	return AdminResponse{UserID: u.UserID, Username: u.UserName, Email: u.Email, Role: u.Role, CreatedAt: u.CreatedAt}
}

func (s *Service) ListAdmins() ([]AdminResponse, error) {
	users, err := s.users.ListByRoles("superadmin", "admin")
	if err != nil {
		return nil, err
	}
	res := make([]AdminResponse, len(users))
	for i := range users {
		res[i] = adminResponse(&users[i])
	}
	return res, nil
}

// CreateAdmin: không qua OTP như đăng ký; email coi như đã xác thực vì superadmin khai, như ADMIN_EMAIL trong .env
func (s *Service) CreateAdmin(req *CreateAdminRequest) (*AdminResponse, error) {
	taken, err := s.users.EmailTaken(req.Email, uuid.Nil) // tính cả tài khoản đã xoá: email vẫn giữ chỗ trong bảng
	if err != nil {
		return nil, err
	}
	if taken {
		return nil, ErrEmailTaken
	}
	hash, err := hashPassword(req.Password)
	if err != nil {
		return nil, err
	}
	verifiedAt := time.Now()
	u := &user.User{UserName: req.Username, Email: req.Email, PasswordHash: &hash, Role: "admin", EmailVerifiedAt: &verifiedAt}
	if err := s.users.Create(u); err != nil {
		return nil, err // 2 lần thêm cùng email cùng lúc: gorm.ErrDuplicatedKey, respondError trả 409
	}
	res := adminResponse(u)
	return &res, nil
}

// GET /admin/admins
func (h *Handler) ListAdmins(c *gin.Context) {
	res, err := h.svc.ListAdmins()
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /admin/admins
func (h *Handler) CreateAdmin(c *gin.Context) {
	req, ok := bind[CreateAdminRequest](c)
	if !ok {
		return
	}
	res, err := h.svc.CreateAdmin(req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}
