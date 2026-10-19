package user

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

type User struct {
	UserID       uuid.UUID `gorm:"type:char(36);primaryKey"`
	UserName     string    `gorm:"type:varchar(255);not null" validate:"required,max=255"`
	PasswordHash *string   `gorm:"type:varchar(255)" json:"-"`
	Avatar       *string   `gorm:"type:varchar(512)" validate:"omitempty,url"`
	Email        string    `gorm:"type:varchar(255);not null;uniqueIndex" validate:"required,email"`
	Phone        *string   `gorm:"type:varchar(20);uniqueIndex" validate:"omitempty,e164"`
	Role         string    `gorm:"type:varchar(20);not null;default:user" validate:"omitempty,oneof=user admin"`
	CreatedAt    time.Time
	UpdatedAt    time.Time
	DeletedAt gorm.DeletedAt `gorm:"index"`
}
func (User) TableName() string { return "users" }
func (u *User) BeforeCreate(tx *gorm.DB) error {
	if u.UserID == uuid.Nil {
		u.UserID = uuid.New()
	}
	return nil
}
