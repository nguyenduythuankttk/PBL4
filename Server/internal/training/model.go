package training

import (
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
)

type StatusEnum string

const (
	Pending StatusEnum = "Pending"
	Running StatusEnum = "Running"
	Done    StatusEnum = "Done"
	Failed  StatusEnum = "Failed"
)

type TrainingJob struct {
	JobID      uint                           `gorm:"primaryKey" json:"job_id"`
	StartedBy  uuid.UUID                      `gorm:"type:char(36);not null;index" json:"-"`
	Status     StatusEnum                     `gorm:"type:varchar(20);not null" validate:"required,oneof=Pending Running Done Failed" json:"status"`
	Error      *string                        `gorm:"type:text" json:"error"`
	CreatedAt  time.Time                      `json:"created_at"`
	FinishedAt *time.Time                     `json:"finished_at"`
	Version    *int                           `json:"version"`
	Skipped    []aiclient.TrainingSkippedFood `gorm:"type:json;serializer:json" json:"skipped"`
	Metrics    *aiclient.TrainingMetrics      `gorm:"type:json;serializer:json" json:"metrics"`
}
