package auth

type RegisterRequest struct {
	Username string  `json:"username" binding:"required,min=3,max=255"`
	Email    string  `json:"email" binding:"required,email,max=255"`
	Password string  `json:"password" binding:"required,min=6"`
	Phone    *string `json:"phone" binding:"omitempty,e164"`
	OTP      string  `json:"otp" binding:"required,len=6,numeric"` // mã gửi qua POST /auth/register/otp
	Role     string  `json:"role" binding:"omitempty,oneof=user seller"` // trống = user (khách hàng)
}

type SendOTPRequest struct {
	Email string `json:"email" binding:"required,email,max=255"`
}

type LoginRequest struct {
	Email    string `json:"email" binding:"required,email"`
	Password string `json:"password" binding:"required"`
}

type RefreshRequest struct {
	RefreshToken string `json:"refresh_token" binding:"required"`
}

type TokenResponse struct {
	AccessToken  string `json:"access_token"`
	RefreshToken string `json:"refresh_token"`
	TokenType    string `json:"token_type"`
	ExpiresIn    int64  `json:"expires_in"`
	// true: đăng nhập Google/Facebook vừa tạo tài khoản mới, app hỏi khách hàng hay chủ quán (POST /users/me/seller)
	IsNew bool `json:"is_new,omitempty"`
}

type OAuthExchangeRequest struct {
	Code         string `json:"code"          binding:"required"`
	CodeVerifier string `json:"code_verifier" binding:"required,min=43,max=128"`
}
