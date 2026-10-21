package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/auth"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/oauth"
)

func registerAuth(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	var providers []oauth.Provider
	if g := cfg.OAuth.Google; g.ClientID != "" {
		providers = append(providers, oauth.NewGoogle(g.ClientID, g.ClientSecret, g.RedirectURL))
	}
	if f := cfg.OAuth.Facebook; f.ClientID != "" {
		providers = append(providers, oauth.NewFacebook(f.ClientID, f.ClientSecret, f.RedirectURL))
	}

	svc := auth.NewService(auth.NewRepository(db), user.NewRepository(db), cfg.JWT, providers, cfg.SMTP)
	h := auth.NewHandler(svc, cfg.OAuth.FrontendURL, cfg.OAuth.MobileRedirectURL, cfg.OAuth.CookieSecure)

	a := rg.Group("/auth")
	{
		a.POST("/register/otp", h.SendRegisterOTP)
		a.POST("/register", h.Register)
		a.POST("/login", h.Login)
		a.POST("/refresh", h.Refresh)
		a.POST("/logout", h.Logout)

		a.GET("/oauth/:provider/login", h.OAuthLogin)
		a.GET("/oauth/:provider/callback", h.OAuthCallback)
		a.POST("/oauth/exchange", h.OAuthExchange)
	}
}
