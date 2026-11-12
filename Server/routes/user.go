package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"gorm.io/gorm"
	"github.com/nguyenduythuankttk/PBL4/server/internal/upload"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware" 
)
func registerUser(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config, images *upload.Uploader){
	repo := user.NewRepository(db)
	svc := user.NewService(repo)
	h := user.NewHandler(svc, images)

	users := rg.Group("/users")
	{
		users.GET("/:id", h.GetProfile)

		auth := users.Group("", middleware.RequireAuth(cfg), requireActiveUser(db))
		{
			auth.GET("/me", h.GetMe)
			auth.PATCH("/me", h.UpdateMe)
			auth.PUT("/me/avatar", h.UpdateAvatar)
			auth.DELETE("/me", h.DeleteMe)
		}
	}
}