package user

type LoginRequest struct {
	Username string `json:"username" binding:"required"`
	Password string `json:"password" binding:"required"`
}

type UpdateRequest struct {
	Username  *string `json:"username"   binding:"omitempty,min=3,max=255"`
	Email     *string `json:"email"      binding:"omitempty,email"` // không đổi được, chỉ nhận lại email hiện tại
	Phone     *string `json:"phone"      binding:"omitempty,e164"`
	AvatarURL *string `json:"avatar_url" binding:"omitempty,url"`
}

type Profile struct {
	Username  string  `json:"username"`
	Email     string  `json:"email"`
	Phone     *string `json:"phone"`
	AvatarURL *string `json:"avatar_url"`
	Role      string  `json:"role"`
}

type PublicProfile struct {
	Username  string  `json:"username"`
	AvatarURL *string `json:"avatar_url"`
}
