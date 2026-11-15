package review

import (
	"context"
	"log"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/jsonlist"
	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
	"go.mongodb.org/mongo-driver/v2/mongo/options"
	"gorm.io/gorm"
)

// Migrate tạo index MongoDB và chép đánh giá cũ từ bảng MySQL cùng tên sang (1 lần, đánh dấu trong collection migrations).
// Bảng MySQL cũ được giữ nguyên để đối chiếu, chép xong có thể xoá tay.
func Migrate(ctx context.Context, db *gorm.DB, mdb *mongo.Database) error {
	for _, t := range []Target{StoreTarget, FoodTarget} {
		// mỗi người 1 đánh giá cho mỗi quán/món (trùng trả 409); index này cũng dùng khi lọc theo quán/món
		if _, err := mdb.Collection(t.collection()).Indexes().CreateOne(ctx, mongo.IndexModel{
			Keys:    bson.D{{Key: t.column(), Value: 1}, {Key: "user_id", Value: 1}},
			Options: options.Index().SetUnique(true),
		}); err != nil {
			return err
		}
		if err := copyFromMySQL(ctx, db, mdb, t); err != nil {
			return err
		}
	}
	return nil
}

// một dòng trong bảng MySQL cũ review_stores / review_foods
type legacyReview struct {
	StoreID   uint
	FoodID    uint
	UserID    string
	Score     int
	Comment   *string
	Images    jsonlist.Strings
	CreatedAt time.Time
	UpdatedAt time.Time
}

func copyFromMySQL(ctx context.Context, db *gorm.DB, mdb *mongo.Database, t Target) error {
	done := mdb.Collection("migrations")
	mark := bson.M{"_id": "mysql_" + t.collection()}
	if n, err := done.CountDocuments(ctx, mark); err != nil || n > 0 {
		return err
	}
	if db.Migrator().HasTable(t.collection()) {
		var rows []legacyReview
		if err := db.Table(t.collection()).Find(&rows).Error; err != nil {
			return err
		}
		docs := make([]any, len(rows))
		for i, row := range rows {
			docs[i] = Response{ReviewID: bson.NewObjectID(), StoreID: row.StoreID, FoodID: row.FoodID, UserID: row.UserID,
				Score: row.Score, Comment: row.Comment, Images: row.Images, CreatedAt: row.CreatedAt, UpdatedAt: row.UpdatedAt}
		}
		if len(docs) > 0 {
			// lần chạy trước bị ngắt giữa chừng: bỏ qua các đánh giá đã chép (trùng index unique)
			_, err := mdb.Collection(t.collection()).InsertMany(ctx, docs, options.InsertMany().SetOrdered(false))
			if err != nil && !mongo.IsDuplicateKeyError(err) {
				return err
			}
		}
		log.Printf("Da chep %d danh gia tu bang MySQL %s sang MongoDB", len(rows), t.collection())
	}
	_, err := done.InsertOne(ctx, mark)
	return err
}
