package review

import (
	"context"
	"errors"

	"go.mongodb.org/mongo-driver/v2/bson"

	"github.com/nguyenduythuankttk/PBL4/server/internal/food"
	"github.com/nguyenduythuankttk/PBL4/server/internal/post"
	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
)

// DeleteByUser xoá đánh giá của tài khoản vừa bị xoá, tính lại điểm các quán liên quan,
// gỡ trả lời + react của người đó. Trả link ảnh đã đi theo để caller xoá file.
func (r *Repository) DeleteByUser(ctx context.Context, userID string) ([]string, error) {
	cur, err := r.coll.Find(ctx, bson.M{"user_id": userID})
	if err != nil {
		return nil, err
	}
	var docs []Response
	if err := cur.All(ctx, &docs); err != nil {
		return nil, err
	}
	var images []string
	targets := map[uint]bool{}
	for _, d := range docs {
		if r.target == StoreTarget {
			targets[d.StoreID] = true
		} else {
			targets[d.FoodID] = true
		}
		images = append(images, d.Images...)
		for _, rp := range d.Replies {
			images = append(images, rp.Images...)
		}
	}
	if _, err := r.coll.DeleteMany(ctx, bson.M{"user_id": userID}); err != nil {
		return images, err
	}
	for id := range targets {
		// write tính lại điểm quán (khoá dòng quán như khi xoá từng đánh giá); quán / món đã bị xoá thì thôi
		err := r.write(ctx, id, func(context.Context) error { return nil })
		if err != nil && !errors.Is(err, store.ErrStoreNotFound) && !errors.Is(err, food.ErrFoodNotFound) {
			return images, err
		}
	}
	more, err := post.PurgeUser(ctx, r.coll, userID)
	return append(images, more...), err
}
