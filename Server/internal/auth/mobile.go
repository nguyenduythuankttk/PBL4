package auth

import (
	"crypto/rand"
	"crypto/subtle"
	"net/http"
	"net/url"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"golang.org/x/oauth2"
)

// Đăng nhập Google/Facebook cho app mobile (RFC 8252 + PKCE):
//  1. app mở trình duyệt tới /oauth/:provider/login?app_challenge=BASE64URL(SHA256(verifier))
//  2. callback chuyển về MOBILE_REDIRECT_URL?code=... (hoặc ?error=...)
//  3. app gửi code + verifier tới POST /oauth/exchange để lấy token.
// Token không đi qua URL: app khác giành được custom scheme cũng không có verifier để đổi.
// Không dùng cookie vì trình duyệt có thể mở login ở host khác host callback (127.0.0.1 với localhost).

const (
	mobileLoginTTL = 10 * time.Minute
	mobileCodeTTL  = time.Minute
	maxMobileFlows = 10_000
)

type mobileFlow struct {
	verifier  string         // PKCE với provider, dùng lúc callback
	challenge string         // PKCE của app, kiểm tra lúc exchange
	tokens    *TokenResponse // có sau callback
	exp       time.Time
}

// ponytail: lưu trong RAM nên chỉ đúng khi chạy 1 instance; nhiều instance thì chuyển sang DB/Redis.
type mobileFlows struct {
	mu sync.Mutex
	m  map[string]mobileFlow
}

func (f *mobileFlows) put(key string, v mobileFlow) bool {
	f.mu.Lock()
	defer f.mu.Unlock()
	now := time.Now()
	for k, x := range f.m {
		if now.After(x.exp) {
			delete(f.m, k)
		}
	}
	if len(f.m) >= maxMobileFlows {
		return false
	}
	f.m[key] = v
	return true
}

// take lấy rồi xoá: mỗi state/code chỉ dùng được một lần.
func (f *mobileFlows) take(key string) (mobileFlow, bool) {
	f.mu.Lock()
	defer f.mu.Unlock()
	v, ok := f.m[key]
	delete(f.m, key)
	return v, ok && time.Now().Before(v.exp)
}

// S256 challenge luôn là 32 byte base64url không padding.
func validChallenge(s string) bool {
	if len(s) != 43 {
		return false
	}
	for _, r := range s {
		if !(r >= 'A' && r <= 'Z' || r >= 'a' && r <= 'z' || r >= '0' && r <= '9' || r == '-' || r == '_') {
			return false
		}
	}
	return true
}

func (h *Handler) mobileLogin(c *gin.Context, state, verifier, challenge, authURL string) {
	if !validChallenge(challenge) {
		h.redirectMobile(c, url.Values{"error": {"invalid_request"}})
		return
	}
	if !h.flows.put("s:"+state, mobileFlow{verifier: verifier, challenge: challenge, exp: time.Now().Add(mobileLoginTTL)}) {
		h.redirectMobile(c, url.Values{"error": {"login_failed"}})
		return
	}
	c.Redirect(http.StatusFound, authURL)
}

func (h *Handler) mobileCallback(c *gin.Context, flow mobileFlow, res *TokenResponse) {
	code := rand.Text()
	if !h.flows.put("c:"+code, mobileFlow{challenge: flow.challenge, tokens: res, exp: time.Now().Add(mobileCodeTTL)}) {
		h.redirectMobile(c, url.Values{"error": {"login_failed"}})
		return
	}
	h.redirectMobile(c, url.Values{"code": {code}})
}

func (h *Handler) redirectMobile(c *gin.Context, q url.Values) {
	c.Redirect(http.StatusFound, h.mobileURL+"?"+q.Encode())
}

// OAuthExchange: POST /auth/oauth/exchange {code, code_verifier} -> token như /auth/login.
func (h *Handler) OAuthExchange(c *gin.Context) {
	var req OAuthExchangeRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		httpx.BindError(c, err)
		return
	}
	flow, ok := h.flows.take("c:" + req.Code)
	challenge := oauth2.S256ChallengeFromVerifier(req.CodeVerifier)
	if !ok || flow.tokens == nil || subtle.ConstantTimeCompare([]byte(challenge), []byte(flow.challenge)) != 1 {
		c.JSON(http.StatusUnauthorized, gin.H{"error": "invalid or expired code"})
		return
	}
	c.JSON(http.StatusOK, flow.tokens)
}
