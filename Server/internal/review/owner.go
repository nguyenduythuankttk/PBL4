package review

import (
	"context"
	"errors"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
	"github.com/nguyenduythuankttk/PBL4/server/pkg/httpx"
	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"gorm.io/gorm"
)

func (r *Repository) Distribution(ctx context.Context, storeID uint) (map[int]int, error) {
	distribution := map[int]int{1: 0, 2: 0, 3: 0, 4: 0, 5: 0}
	cur, err := r.coll.Aggregate(ctx, mongo.Pipeline{
		{{Key: "$match", Value: bson.M{"store_id": storeID}}},
		{{Key: "$group", Value: bson.M{"_id": "$score", "count": bson.M{"$sum": 1}}}},
	})
	if err != nil {
		return nil, err
	}
	var groups []struct {
		Score int `bson:"_id"`
		Count int `bson:"count"`
	}
	if err := cur.All(ctx, &groups); err != nil {
		return nil, err
	}
	for _, g := range groups {
		distribution[g.Score] = g.Count
	}
	return distribution, nil
}

func (h *Handler) OwnerList(c *gin.Context) {
	id, ok := httpx.ParseID(c, "id")
	if !ok {
		return
	}
	filter := c.DefaultQuery("filter", "all")
	if filter != "all" && filter != "unanswered" {
		c.JSON(http.StatusBadRequest, gin.H{"error": "invalid filter"})
		return
	}
	var q ListQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		httpx.BindError(c, err)
		return
	}
	result, err := h.svc.ownerList(c.Request.Context(), viewer(c), id, filter, q)
	if err != nil {
		respondError(c, err)
		return
	}
	c.JSON(http.StatusOK, result)
}

func (s *Service) ownerList(ctx context.Context, ownerID string, id uint, filter string, q ListQuery) (*OwnerListResponse, error) {
	repo := s.repo
	var st store.Store
	err := repo.db.WithContext(ctx).Select("rating, rating_count").Where("store_id = ? AND owner_id = ?", id, ownerID).Take(&st).Error
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, store.ErrNoStore
	}
	if err != nil {
		return nil, err
	}
	unanswered := bson.M{"store_id": id, "replies.user_id": bson.M{"$ne": ownerID}}
	match := bson.M{"store_id": id}
	if filter == "unanswered" {
		match = unanswered
	}
	page, err := repo.list(ctx, match, q)
	if err != nil {
		return nil, err
	}
	res := &OwnerListResponse{ListResponse: page}
	res.Summary.Average, res.Summary.Count, res.Summary.Unanswered = st.Rating, st.RatingCount, page.Total
	if filter == "all" {
		res.Summary.Unanswered, err = repo.coll.CountDocuments(ctx, unanswered)
		if err != nil {
			return nil, err
		}
	}
	return res, s.presentList(ownerID, page)
}
