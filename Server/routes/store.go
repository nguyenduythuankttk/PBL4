package routes

import (
	"github.com/gin-gonic/gin"
	"gorm.io/gorm"

	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
)

func registerStore(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	repo := store.NewRepository(db)
	svc := store.NewService(repo)
	h := store.NewHandler(svc)

	stores := rg.Group("/stores")
	{
		admin := stores.Group("", middleware.RequireAuth(cfg), middleware.RequireRole("admin"))
		{
			admin.POST("", h.CreateStore)
		}
	}
}
