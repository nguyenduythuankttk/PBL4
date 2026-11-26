package training

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"sync"
	"time"

	"github.com/google/uuid"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/aiclient"
)

const restartError = "AI khởi động lại giữa lượt, bấm Train lại"

type Service struct {
	repo *Repository
	ai   *aiclient.Client
	// Chờ lệnh /train đăng ký với AI trước khi GET hỏi trạng thái của job Pending.
	jobsMu sync.Mutex
}

func NewService(repo *Repository, ai *aiclient.Client) *Service {
	return &Service{repo: repo, ai: ai}
}

func (s *Service) Models(ctx context.Context) (aiclient.TrainingModels, error) {
	models, err := s.ai.Models(ctx)
	if err != nil {
		return models, err
	}
	var names foodNames
	for _, version := range models.Versions {
		names.addScores(version.Foods)
	}
	if err := names.load(ctx, s.repo); err != nil {
		return models, err
	}
	for i := range models.Versions {
		names.fillScores(models.Versions[i].Foods)
	}
	return models, nil
}

func (s *Service) StartJob(ctx context.Context, startedBy uuid.UUID) (*TrainingJob, error) {
	s.jobsMu.Lock()
	defer s.jobsMu.Unlock()

	active, err := s.repo.hasActiveJob(ctx)
	if err != nil {
		return nil, err
	}
	if active {
		return nil, &aiclient.TrainingHTTPError{Status: http.StatusConflict, Message: "training already running"}
	}
	foods, err := s.repo.labeledFoods(ctx)
	if err != nil {
		return nil, err
	}
	job := &TrainingJob{
		StartedBy: startedBy,
		Status:    Pending,
		Skipped:   []aiclient.TrainingSkippedFood{},
	}
	if err := s.repo.createJob(ctx, job); err != nil {
		return nil, err
	}

	// Lượt đã được ghi vào DB, nên hoàn tất việc gửi và cập nhật kể cả khi web ngắt kết nối.
	ctx = context.WithoutCancel(ctx)
	state, err := s.ai.Train(ctx, job.JobID, foods)
	if err == nil {
		err = applyStatus(job, state)
	}
	if err != nil {
		markFailed(job, err.Error())
		return nil, errors.Join(err, s.repo.updateJob(ctx, job))
	}
	if err := s.repo.updateJob(ctx, job); err != nil {
		return nil, err
	}
	return job, nil
}

func (s *Service) Jobs(ctx context.Context) ([]TrainingJob, error) {
	s.jobsMu.Lock()
	defer s.jobsMu.Unlock()

	jobs, err := s.repo.recentJobs(ctx)
	if err != nil {
		return nil, err
	}
	for i := range jobs {
		job := &jobs[i]
		if job.Status != Pending && job.Status != Running {
			continue
		}
		state, err := s.ai.TrainStatus(ctx, job.JobID)
		var upstream *aiclient.TrainingHTTPError
		switch {
		case err == nil:
			if err := applyStatus(job, state); err != nil {
				return nil, err
			}
		case errors.As(err, &upstream) && upstream.Status == http.StatusNotFound:
			markFailed(job, restartError)
		default:
			return nil, err
		}
		if err := s.repo.updateJob(ctx, job); err != nil {
			return nil, err
		}
	}
	var names foodNames
	for _, job := range jobs {
		for _, skipped := range job.Skipped {
			names.ids = append(names.ids, skipped.FoodID)
		}
		if job.Metrics != nil {
			names.addScores(job.Metrics.Foods)
		}
	}
	if err := names.load(ctx, s.repo); err != nil {
		return nil, err
	}
	for i := range jobs {
		job := &jobs[i]
		if job.Skipped == nil {
			job.Skipped = []aiclient.TrainingSkippedFood{}
		}
		for k := range job.Skipped {
			skipped := &job.Skipped[k]
			skipped.Name = names.get(&skipped.FoodID, skipped.Label)
		}
		if job.Metrics != nil {
			names.fillScores(job.Metrics.Foods)
		}
	}
	return jobs, nil
}

func applyStatus(job *TrainingJob, state aiclient.TrainingStatus) error {
	status := StatusEnum(state.Status)
	if state.JobID != job.JobID || (status != Pending && status != Running && status != Done && status != Failed) {
		return aiclient.ErrTrainingUnavailable
	}
	job.Status, job.FinishedAt, job.Version, job.Error = status, state.FinishedAt, state.Version, state.Error
	job.Skipped, job.Metrics = state.Skipped, state.Metrics
	if job.Skipped == nil {
		job.Skipped = []aiclient.TrainingSkippedFood{}
	}
	return nil
}

func markFailed(job *TrainingJob, message string) {
	now := time.Now().UTC()
	job.Status, job.FinishedAt, job.Error = Failed, &now, &message
}

type foodNames struct {
	ids     []uint
	labels  []string
	byID    map[uint]string
	byLabel map[string]string
}

func (n *foodNames) addScores(scores []aiclient.TrainingFoodScore) {
	for _, score := range scores {
		if score.FoodID != nil {
			n.ids = append(n.ids, *score.FoodID)
		} else if score.Label != "" {
			n.labels = append(n.labels, score.Label)
		}
	}
}

func (n *foodNames) load(ctx context.Context, repo *Repository) error {
	foods, err := repo.foodNames(ctx, n.ids, n.labels)
	if err != nil {
		return err
	}
	n.byID = make(map[uint]string, len(foods))
	n.byLabel = make(map[string]string, len(foods))
	for _, dish := range foods {
		n.byID[dish.FoodID] = dish.Name
		n.byLabel[dish.Label] = dish.Name
	}
	return nil
}

func (n foodNames) get(id *uint, label string) string {
	if id != nil {
		if name := n.byID[*id]; name != "" {
			return name
		}
	} else if name := n.byLabel[label]; name != "" {
		return name
	}
	if label != "" {
		return label
	}
	if id != nil {
		return fmt.Sprintf("Món #%d", *id)
	}
	return ""
}

func (n foodNames) fillScores(scores []aiclient.TrainingFoodScore) {
	for i := range scores {
		scores[i].Name = n.get(scores[i].FoodID, scores[i].Label)
	}
}
