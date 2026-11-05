package post

import (
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
	"go.mongodb.org/mongo-driver/v2/bson"
)

// Post là document trong collection posts.
// Reactions: user_id -> loại react, mỗi người 1 react, đặt/đổi/bỏ bằng 1 lệnh $set/$unset.
// ponytail: react nằm luôn trong bài (document tối đa 16MB ~ vài trăm nghìn lượt); tách collection riêng nếu có bài đông như vậy
type Post struct {
	ID        bson.ObjectID     `bson:"_id"`
	UserID    string            `bson:"user_id"`
	Caption   *string           `bson:"caption"`
	Images    []string          `bson:"images"`
	Reactions map[string]string `bson:"reactions"`
	CreatedAt time.Time         `bson:"created_at"`
}

// Reply: 1 trả lời, nằm trong mảng replies của document cha (bình luận bài đăng hoặc đánh giá quán/món).
// Trả lời một trả lời vẫn vào cùng mảng (app chèn sẵn @tên) nên chỉ có 1 lớp, như Facebook.
// Reactions: user_id -> loại react, như bài đăng.
type Reply struct {
	ID        bson.ObjectID     `bson:"_id"`
	UserID    string            `bson:"user_id"`
	Content   *string           `bson:"content"`
	Images    jsonlist.Strings  `bson:"images"`
	Reactions map[string]string `bson:"reactions,omitempty"`
	CreatedAt time.Time         `bson:"created_at"`
	UpdatedAt time.Time         `bson:"updated_at"`
}

// Comment là document trong collection post_comments: bình luận của bài, kèm các trả lời của nó.
// ponytail: trả lời nằm trong document bình luận (tối đa 16MB, cỡ chục nghìn trả lời); tách collection nếu có bình luận đông như vậy
type Comment struct {
	Reply   `bson:",inline"`
	PostID  bson.ObjectID `bson:"post_id"`
	Replies []Reply       `bson:"replies,omitempty"`
}
