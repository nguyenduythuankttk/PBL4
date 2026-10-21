package routes

import (
	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/config"
	"github.com/nguyenduythuankttk/PBL4/server/internal/favorite"
	"github.com/nguyenduythuankttk/PBL4/server/middleware"
	"gorm.io/gorm"
)

func registerFavorite(api *gin.RouterGroup, db *gorm.DB, cfg *config.Config) {
	favorites := api.Group("/users/me/favorites", middleware.RequireAuth(cfg), requireActiveUser(db))
	for _, target := range []struct {
		path string
		kind favorite.Target
	}{
		{"/stores", favorite.StoreTarget},
		{"/foods", favorite.FoodTarget},
	} {
		h := favorite.NewHandler(favorite.NewService(favorite.NewRepository(db, target.kind)))
		group := favorites.Group(target.path)
		group.GET("", h.List)
		group.POST("", h.Create)
		group.GET("/:id", h.Get)
		group.PUT("/:id", h.Put)
		group.DELETE("/:id", h.Delete)
	}
}
