package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"gorm.io/gorm"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
	"github.com/nguyenduythuankttk/PBL4/server/middleware" 
)
func registerUser(rg *gin.RouterGroup, db *gorm.DB, cfg *config.Config){
	repo := user.NewRepository(db)
	svc := user.NewService(repo)
	h := user.NewHandler(svc)

	users := rg.Group("/users")
	{
		// public
		users.GET("/:id", h.GetProfile)

		// cần đăng nhập
		auth := users.Group("", middleware.RequireAuth(cfg))
		{
			auth.GET("/me", h.GetMe)
			auth.PATCH("/me", h.UpdateMe)
			auth.DELETE("/me", h.DeleteMe)
		}
	}
}