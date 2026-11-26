package training

import (
	"context"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
	"gorm.io/gorm"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository { return &Repository{db: db} }

func (r *Repository) hasActiveJob(ctx context.Context) (bool, error) {
	var count int64
	err := r.db.WithContext(ctx).Model(&TrainingJob{}).
		Where("status IN ?", []StatusEnum{Pending, Running}).Count(&count).Error
	return count > 0, err
}

func (r *Repository) createJob(ctx context.Context, job *TrainingJob) error {
	return r.db.WithContext(ctx).Create(job).Error
}

func (r *Repository) recentJobs(ctx context.Context) ([]TrainingJob, error) {
	jobs := make([]TrainingJob, 0)
	err := r.db.WithContext(ctx).Order("created_at DESC, job_id DESC").Limit(20).Find(&jobs).Error
	return jobs, err
}

func (r *Repository) updateJob(ctx context.Context, job *TrainingJob) error {
	return r.db.WithContext(ctx).Model(job).
		Where("status IN ?", []StatusEnum{Pending, Running}).
		Select("Status", "FinishedAt", "Version", "Skipped", "Metrics", "Error").Updates(job).Error
}

func (r *Repository) labeledFoods(ctx context.Context) ([]aiclient.TrainingFood, error) {
	foods := make([]aiclient.TrainingFood, 0)
	err := r.db.WithContext(ctx).Model(&food.Food{}).Select("food_id", "label", "name").
		Where("TRIM(label) <> ''").Order("food_id").Find(&foods).Error
	return foods, err
}

func (r *Repository) foodLabel(ctx context.Context, id uint) (string, error) {
	var dish food.Food
	err := r.db.WithContext(ctx).Select("label").First(&dish, id).Error
	return dish.Label, err
}

func (r *Repository) foodNames(ctx context.Context, ids []uint, labels []string) ([]food.Food, error) {
	if len(ids) == 0 && len(labels) == 0 {
		return nil, nil
	}
	var foods []food.Food
	err := r.db.WithContext(ctx).Select("food_id", "label", "name").
		Where("food_id IN ? OR label IN ?", ids, labels).Find(&foods).Error
	return foods, err
}
