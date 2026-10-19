package device

import (
	"time"

	"github.com/google/uuid"
)
type Device struct{
	DeviceID uint `gorm:"primaryKey"`
	OwnerID uuid.UUID `gorm:"type:varchar(255),not null"`
	Key string 
	ShareCode string 
	ShareExp time.Duration
	LastSeenAt time.Time 
}
type DeviceMember struct{
	DeviceID uint `gorm:"primaryKey"`
	UserID uuid.UUID `gorm:"type:varchar(255),not null"`
	UsedAt time.Time 
}
