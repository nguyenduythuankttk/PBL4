package history

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/internal/user"
)

type SearchHistory struct {
	HistoryID uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;index"`
	Keyword   string    `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	CreatedAt time.Time
	User      user.User `gorm:"belongsTo:User;foreignKey:UserID;references:UserID;constraint:OnDelete:CASCADE"`
}
