package food

import (
	"time"

	"github.com/google/uuid"
)

type Food struct {
	FoodID      uint     `gorm:"primaryKey"`
	Name        string   `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Label       string   `gorm:"type:varchar(255);not null;uniqueIndex" validate:"required,max=255"`
	SearchKey   []string `gorm:"type:json;serializer:json"`
	Description *string  `gorm:"type:text"`
	CreatedAt   time.Time
	UpdatedAt   time.Time
	Images      []FoodImage `gorm:"foreignKey:FoodID;references:FoodID;constraint:OnDelete:CASCADE"`
}

type FoodImage struct {
	ImageID    uint       `gorm:"primaryKey"`
	FoodID     uint       `gorm:"not null;index"`
	UploaderID *uuid.UUID `gorm:"type:char(36);index"`
	URL        string     `gorm:"type:varchar(512);not null" validate:"required,url"`
	IsCover    bool       `gorm:"not null;default:false"`
	SortOrder  int        `gorm:"not null;default:0"`
	CreatedAt  time.Time
}
