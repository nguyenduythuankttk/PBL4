package history

import (
	"time"

	"github.com/google/uuid"
)

type SearchHistory struct {
	HistoryID uint      `gorm:"primaryKey"`
	UserID    uuid.UUID `gorm:"type:char(36);not null;index"`
	Keyword   string    `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	CreatedAt time.Time
}
