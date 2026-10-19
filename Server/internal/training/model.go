package training

import (
	"time"

	"github.com/google/uuid"
)

type StatusEnum string

const (
	Pending StatusEnum = "Pending"
	Running StatusEnum = "Running"
	Done    StatusEnum = "Done"
	Failed  StatusEnum = "Failed"
)

type TrainingJob struct {
	JobID      uint       `gorm:"primaryKey"`
	StartedBy  uuid.UUID  `gorm:"type:char(36);not null;index"`
	Status     StatusEnum `gorm:"type:varchar(20);not null" validate:"required,oneof=Pending Running Done Failed"`
	Error      *string    `gorm:"type:text"`
	CreatedAt  time.Time
	FinishedAt *time.Time
}
