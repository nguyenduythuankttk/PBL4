package review

import (
	"context"
	"log"
	"math"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/internal/store"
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

// Reconcile chạy lúc khởi động, như menu.DeleteOrphans. MongoDB không có khoá ngoại tới MySQL nên xoá quán/món
// mà xoá đánh giá lỗi (deleteReviews chỉ ghi log) thì còn đánh giá mồ côi: xoá đi. Ghi đánh giá xong mà lưu điểm
// quán lỗi (write) thì điểm quán lệch: tính lại từ MongoDB. Trả số đánh giá mồ côi đã xoá.
func Reconcile(ctx context.Context, db *gorm.DB, mdb *mongo.Database) (int64, error) {
	var deleted int64
	for _, t := range []Target{StoreTarget, FoodTarget} {
		var ids []uint
		if err := db.Model(t.model()).Pluck(t.column(), &ids).Error; err != nil {
			return deleted, err
		}
		if len(ids) == 0 { // bảng trống (DB mới hoặc trỏ nhầm DB): đừng xoá sạch đánh giá
			continue
		}
		// ponytail: $nin cả danh sách id, ổn tới cỡ trăm nghìn quán/món; lớn hơn thì so theo lô
		res, err := mdb.Collection(t.collection()).DeleteMany(ctx, bson.M{t.column(): bson.M{"$nin": ids}})
		if err != nil {
			return deleted, err
		}
		deleted += res.DeletedCount
	}

	cur, err := mdb.Collection(StoreTarget.collection()).Aggregate(ctx, mongo.Pipeline{{{Key: "$group", Value: bson.M{
		"_id": "$store_id", "rating": bson.M{"$avg": "$score"}, "count": bson.M{"$sum": 1}}}}})
	if err != nil {
		return deleted, err
	}
	var stats []struct {
		StoreID uint    `bson:"_id"`
		Rating  float64 `bson:"rating"`
		Count   int     `bson:"count"`
	}
	if err := cur.All(ctx, &stats); err != nil {
		return deleted, err
	}
	want := make(map[uint]store.Store, len(stats))
	for _, s := range stats {
		want[s.StoreID] = store.Store{Rating: s.Rating, RatingCount: s.Count}
	}
	var stores []store.Store
	if err := db.Select("store_id", "rating", "rating_count").Find(&stores).Error; err != nil {
		return deleted, err
	}
	for _, s := range stores {
		w := want[s.StoreID] // quán không còn đánh giá: 0 điểm, 0 lượt
		// rating là decimal(3,2): MySQL làm tròn 2 chữ số nên lệch tới 0.005 vẫn là khớp
		if s.RatingCount == w.RatingCount && math.Abs(s.Rating-w.Rating) <= 0.005 {
			continue
		}
		log.Printf("Diem quan %d lech MongoDB: %.2f (%d) -> %.2f (%d)", s.StoreID, s.Rating, s.RatingCount, w.Rating, w.RatingCount)
		// UpdateColumns: chỉ sửa số liệu, không đổi updated_at của quán
		if err := db.Model(&s).UpdateColumns(map[string]any{"rating": w.Rating, "rating_count": w.RatingCount}).Error; err != nil {
			return deleted, err
		}
	}
	return deleted, nil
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
