package post

import (
	"context"

	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
)

// Xoá dữ liệu MongoDB của tài khoản vừa bị xoá (MongoDB không có khoá ngoại tới bảng users bên MySQL).
// Các hàm trả link ảnh của mọi document / trả lời đã xoá để caller xoá file trên R2 / UPLOAD_DIR.

// DeleteByUser xoá bài của userID kèm mọi bình luận dưới bài, bình luận của userID ở bài người khác,
// rồi gỡ trả lời và react của userID.
func (r *Repository) DeleteByUser(ctx context.Context, userID string) ([]string, error) {
	var posts []Post
	if err := findAll(ctx, r.posts, bson.M{"user_id": userID}, &posts); err != nil {
		return nil, err
	}
	var images []string
	ids := make([]bson.ObjectID, len(posts))
	for i, p := range posts {
		ids[i] = p.ID
		images = append(images, p.Images...)
	}
	comments := bson.M{"$or": bson.A{bson.M{"post_id": bson.M{"$in": ids}}, bson.M{"user_id": userID}}}
	var docs []Comment
	if err := findAll(ctx, r.comments, comments, &docs); err != nil {
		return images, err
	}
	for _, c := range docs {
		images = append(images, c.Images...)
		for _, rp := range c.Replies {
			images = append(images, rp.Images...)
		}
	}
	if _, err := r.comments.DeleteMany(ctx, comments); err != nil {
		return images, err
	}
	if _, err := r.posts.DeleteMany(ctx, bson.M{"user_id": userID}); err != nil {
		return images, err
	}
	more, err := PurgeUser(ctx, r.comments, userID)
	images = append(images, more...)
	if err != nil {
		return images, err
	}
	return images, unsetReaction(ctx, r.posts, "reactions", userID)
}

// PurgeUser gỡ trả lời và react của userID trong collection có mảng replies + map reactions
// (bình luận bài đăng, đánh giá quán / món). Trả ảnh của các trả lời bị gỡ.
func PurgeUser(ctx context.Context, coll *mongo.Collection, userID string) ([]string, error) {
	var docs []struct {
		Replies []Reply `bson:"replies"`
	}
	mine := bson.M{"replies.user_id": userID}
	if err := findAll(ctx, coll, mine, &docs); err != nil {
		return nil, err
	}
	var images []string
	for _, d := range docs {
		for _, rp := range d.Replies {
			if rp.UserID == userID {
				images = append(images, rp.Images...)
			}
		}
	}
	if _, err := coll.UpdateMany(ctx, mine, bson.M{"$pull": bson.M{"replies": bson.M{"user_id": userID}}}); err != nil {
		return images, err
	}
	if err := unsetReaction(ctx, coll, "reactions", userID); err != nil {
		return images, err
	}
	return images, unsetReaction(ctx, coll, "replies.$[].reactions", userID)
}

// unsetReaction bỏ react của userID ở field (vd "reactions", "replies.$[].reactions") trên mọi document có react đó
func unsetReaction(ctx context.Context, coll *mongo.Collection, field, userID string) error {
	where := "reactions." + userID
	if field != "reactions" {
		where = "replies." + where
	}
	_, err := coll.UpdateMany(ctx, bson.M{where: bson.M{"$exists": true}}, bson.M{"$unset": bson.M{field + "." + userID: ""}})
	return err
}

func findAll(ctx context.Context, coll *mongo.Collection, filter bson.M, out any) error {
	cur, err := coll.Find(ctx, filter)
	if err != nil {
		return err
	}
	return cur.All(ctx, out)
}
