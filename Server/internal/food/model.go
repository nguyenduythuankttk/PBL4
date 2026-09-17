package food

import "time"

type Food struct {
	FoodID      uint     `gorm:"primaryKey"`
	Name        string   `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	Label       string   `gorm:"type:varchar(255);not null;uniqueIndex" validate:"required,max=255"`
	SearchKey   []string `gorm:"type:json;serializer:json"`
	ImageURL    *string  `gorm:"type:varchar(512)" validate:"omitempty,url"`
	Description *string  `gorm:"type:text"`
	CreatedAt   time.Time
	UpdatedAt   time.Time
}
