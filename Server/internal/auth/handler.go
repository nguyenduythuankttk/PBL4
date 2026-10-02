package auth

import (
	"crypto/rand"
	"errors"
	"log"
	"net/http"
	"net/url"
	"strconv"

	"github.com/gin-gonic/gin"
	"golang.org/x/oauth2"
	"gorm.io/gorm"
)

const (
	cookieState    = "oauth_state_"
	cookieVerifier = "oauth_verifier_"
	cookieMaxAge   = 10 * 60 // giây: thời gian tối đa để người dùng đăng nhập xong bên Google/Facebook

	
	frontendCallbackPath = "/auth/callback"
	frontendLoginPath    = "/login"
)

type Handler struct {
	svc          *Service
	frontendURL  string
	secureCookie bool // true khi chạy https
}

func NewHandler(svc *Service, frontendURL string, secureCookie bool) *Handler {
	return &Handler{svc: svc, frontendURL: frontendURL, secureCookie: secureCookie}
}

func respondError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrInvalidCredentials), errors.Is(err, ErrInvalidRefresh):
		c.JSON(http.StatusUnauthorized, gin.H{"error": err.Error()})
	case errors.Is(err, ErrEmailTaken), errors.Is(err, ErrPhoneTaken):
		c.JSON(http.StatusConflict, gin.H{"error": err.Error()})
	case errors.Is(err, gorm.ErrDuplicatedKey):
		// 2 request đăng ký trùng gửi cùng lúc, lọt qua bước kiểm tra trước
		c.JSON(http.StatusConflict, gin.H{"error": "email or phone already in use"})
	case errors.Is(err, ErrPasswordTooLong):
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
	default:
		log.Printf("auth: %v", err)
		c.JSON(http.StatusInternalServerError, gin.H{"error": "internal server error"})
	}
}



// POST /auth/register
func (h *Handler) Register(c *gin.Context) {
	var req RegisterRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Register(&req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusCreated, res)
}

// POST /auth/login
func (h *Handler) Login(c *gin.Context) {
	var req LoginRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Login(&req)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /auth/refresh: access token hết hạn (API trả 401) thì client gọi để lấy cặp token mới
func (h *Handler) Refresh(c *gin.Context) {
	var req RefreshRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	res, err := h.svc.Refresh(req.RefreshToken)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, res)
}

// POST /auth/logout: thu hồi refresh token -> 204
func (h *Handler) Logout(c *gin.Context) {
	var req RefreshRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	if err := h.svc.Logout(req.RefreshToken); err != nil {
		respondError(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

// ================= đăng nhập bằng Google/Facebook =================

// GET /auth/oauth/:provider/login
// Web mở link này (dùng thẻ <a>, không dùng fetch) -> server chuyển trình duyệt sang trang đăng nhập của provider.
func (h *Handler) OAuthLogin(c *gin.Context) {
	provider := c.Param("provider")
	state := rand.Text() // chống CSRF: callback phải trả về đúng giá trị này
	verifier := oauth2.GenerateVerifier()

	authURL, err := h.svc.OAuthURL(provider, state, verifier)
	if err != nil {
		h.redirectError(c, errorCode(err))
		return
	}
	h.setCookie(c, cookieState+provider, state, cookieMaxAge)
	h.setCookie(c, cookieVerifier+provider, verifier, cookieMaxAge)
	c.Redirect(http.StatusFound, authURL)
}

// GET /auth/oauth/:provider/callback?code=&state=
// Provider chuyển trình duyệt về đây sau khi người dùng đồng ý (hoặc bấm huỷ).
func (h *Handler) OAuthCallback(c *gin.Context) {
	provider := c.Param("provider")
	savedState, _ := c.Cookie(cookieState + provider)
	verifier, _ := c.Cookie(cookieVerifier + provider)
	// cookie chỉ dùng 1 lần
	h.setCookie(c, cookieState+provider, "", -1)
	h.setCookie(c, cookieVerifier+provider, "", -1)

	if c.Query("error") != "" { // người dùng bấm huỷ trên trang của provider
		h.redirectError(c, "access_denied")
		return
	}
	code, state := c.Query("code"), c.Query("state")
	if code == "" || state == "" || savedState == "" || verifier == "" || state != savedState {
		h.redirectError(c, "invalid_state")
		return
	}

	res, err := h.svc.OAuthCallback(c.Request.Context(), provider, code, verifier)
	if err != nil {
		log.Printf("oauth callback %s: %v", provider, err)
		h.redirectError(c, errorCode(err))
		return
	}

	// token để sau dấu #: trình duyệt không gửi phần này lên server, không lọt vào log
	frag := url.Values{
		"access_token":  {res.AccessToken},
		"refresh_token": {res.RefreshToken},
		"token_type":    {res.TokenType},
		"expires_in":    {strconv.FormatInt(res.ExpiresIn, 10)},
	}
	c.Redirect(http.StatusFound, h.frontendURL+frontendCallbackPath+"#"+frag.Encode())
}

func (h *Handler) setCookie(c *gin.Context, name, value string, maxAge int) {
	// Lax: cookie vẫn được gửi khi provider chuyển hướng về callback
	c.SetSameSite(http.SameSiteLaxMode)
	c.SetCookie(name, value, maxAge, "/", "", h.secureCookie, true)
}

func (h *Handler) redirectError(c *gin.Context, code string) {
	c.Redirect(http.StatusFound, h.frontendURL+frontendLoginPath+"?error="+url.QueryEscape(code))
}

// mã lỗi gửi cho web, không gửi nguyên văn lỗi nội bộ
func errorCode(err error) string {
	switch {
	case errors.Is(err, ErrUnknownProvider):
		return "unsupported_provider"
	case errors.Is(err, ErrEmailMissing):
		return "email_missing"
	case errors.Is(err, ErrEmailNotVerified):
		return "email_not_verified"
	case errors.Is(err, ErrEmailTaken):
		return "email_taken"
	default:
		return "login_failed"
	}
}
