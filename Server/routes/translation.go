package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/translation"
)

func registerTranslation(api *gin.RouterGroup, cfg *config.Config) {
	provider := translation.NewHTTPProvider(cfg.Translation.LibreURL, cfg.Translation.LibreKey, cfg.Translation.MyMemoryEmail)
	provider.GoogleKey = cfg.Translation.GoogleKey
	provider.AzureKey, provider.AzureRegion, provider.AzureEndpoint = cfg.Translation.AzureKey, cfg.Translation.AzureRegion, cfg.Translation.AzureEndpoint
	handler := translation.NewHandler(translation.NewService(provider))
	// Welcome and login screens also need translations, before a token exists.
	api.POST("/translations", handler.Translate)
}
