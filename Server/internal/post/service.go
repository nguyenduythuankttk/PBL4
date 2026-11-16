package post

import (
	"context"
	"errors"
	"strings"
	"time"

	"go.mongodb.org/mongo-driver/v2/bson"
	"go.mongodb.org/mongo-driver/v2/mongo"
)

var (
	ErrPostNotFound    = errors.New("post not found")
	ErrCommentNotFound = errors.New("comment not found")
	ErrEmptyComment    = errors.New("provide content or image_urls")
)

type Service struct {
	repo *Repository
}

func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

func notFound(err, as error) error {
	if errors.Is(err, mongo.ErrNoDocuments) {
		return as
	}
	return err
}

// clean: chuỗi rỗng hoặc chỉ có khoảng trắng lưu thành null
func clean(text *string) *string {
	if text == nil {
		return nil
	}
	value := strings.TrimSpace(*text)
	if value == "" {
		return nil
	}
	return &value
}

func now() time.Time { return time.Now().Truncate(time.Millisecond) } // MongoDB lưu thời gian tới mili giây

// viewer: user_id của người xem để trả my_reaction, "" với khách
func (s *Service) List(ctx context.Context, viewer string, q ListQuery) (*Page[Response], error) {
	posts, total, err := s.repo.List(ctx, q)
	if err != nil {
		return nil, err
	}
	items, err := s.responses(ctx, viewer, posts)
	if err != nil {
		return nil, err
	}
	return &Page[Response]{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

func (s *Service) Get(ctx context.Context, viewer string, id bson.ObjectID) (*Response, error) {
	p, err := s.repo.Find(ctx, id)
	if err != nil {
		return nil, notFound(err, ErrPostNotFound)
	}
	return s.one(ctx, viewer, p)
}

func (s *Service) Create(ctx context.Context, userID string, req *CreateRequest) (*Response, error) {
	p := &Post{ID: bson.NewObjectID(), UserID: userID, Caption: clean(req.Caption), Images: req.ImageURLs,
		Reactions: map[string]string{}, CreatedAt: now()}
	if err := s.repo.Create(ctx, p); err != nil {
		return nil, err
	}
	return s.one(ctx, userID, p)
}

// Update thay toàn bộ caption + ảnh (như sửa bình luận); bài của người khác trả 404, admin cũng không sửa được
func (s *Service) Update(ctx context.Context, userID string, id bson.ObjectID, req *CreateRequest) (*Response, error) {
	p := &Post{ID: id, UserID: userID, Caption: clean(req.Caption), Images: req.ImageURLs}
	if err := s.repo.Update(ctx, p); err != nil {
		return nil, notFound(err, ErrPostNotFound)
	}
	return s.one(ctx, userID, p)
}

// Delete: bài của người khác trả 404, trừ admin (kiểm duyệt)
func (s *Service) Delete(ctx context.Context, userID string, admin bool, id bson.ObjectID) error {
	return notFound(s.repo.Delete(ctx, id, userID, admin), ErrPostNotFound)
}

// React: kind rỗng là bỏ react
func (s *Service) React(ctx context.Context, userID string, id bson.ObjectID, kind string) (*Response, error) {
	p, err := s.repo.React(ctx, id, userID, kind)
	if err != nil {
		return nil, notFound(err, ErrPostNotFound)
	}
	return s.one(ctx, userID, p)
}

func (s *Service) one(ctx context.Context, viewer string, p *Post) (*Response, error) {
	items, err := s.responses(ctx, viewer, []Post{*p})
	if err != nil {
		return nil, err
	}
	return &items[0], nil
}

// responses ghép người đăng, đếm react theo loại và số bình luận cho cả trang bài đăng
func (s *Service) responses(ctx context.Context, viewer string, posts []Post) ([]Response, error) {
	items := make([]Response, len(posts))
	if len(posts) == 0 {
		return items, nil
	}
	ids := make([]bson.ObjectID, len(posts))
	users := make([]string, len(posts))
	for i, p := range posts {
		ids[i], users[i] = p.ID, p.UserID
	}
	authors, err := Authors(s.repo.db, users)
	if err != nil {
		return nil, err
	}
	comments, err := s.repo.CommentCounts(ctx, ids)
	if err != nil {
		return nil, err
	}
	for i, p := range posts {
		res := Response{PostID: p.ID, UserID: p.UserID, Caption: p.Caption, Images: p.Images,
			ReactionSummary: Summarize(p.Reactions, viewer), CommentCount: comments[p.ID], CreatedAt: p.CreatedAt}
		if a, ok := authors[p.UserID]; ok {
			res.Author = &a
		}
		items[i] = res
	}
	return items, nil
}

// ================= bình luận =================

// Comments: 1 trang bình luận (mới nhất trước), mỗi bình luận kèm các trả lời (cũ trước)
func (s *Service) Comments(ctx context.Context, viewer string, postID bson.ObjectID, q ListQuery) (*Page[*CommentResponse], error) {
	if _, err := s.repo.Find(ctx, postID); err != nil {
		return nil, notFound(err, ErrPostNotFound)
	}
	comments, total, err := s.repo.Comments(ctx, postID, q)
	if err != nil {
		return nil, err
	}
	items, err := s.commentResponses(viewer, comments...)
	if err != nil {
		return nil, err
	}
	return &Page[*CommentResponse]{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
}

// comment kiểm tra nội dung gửi lên như trả lời: cần chữ hoặc ít nhất 1 ảnh
func comment(userID string, postID bson.ObjectID, req *CommentRequest) (*Comment, error) {
	r, err := newReply(userID, req)
	if err != nil {
		return nil, err
	}
	return &Comment{Reply: *r, PostID: postID}, nil
}

func (s *Service) AddComment(ctx context.Context, userID string, postID bson.ObjectID, req *CommentRequest) (*CommentResponse, error) {
	c, err := comment(userID, postID, req)
	if err != nil {
		return nil, err
	}
	if _, err := s.repo.Find(ctx, postID); err != nil {
		return nil, notFound(err, ErrPostNotFound)
	}
	c.ID, c.CreatedAt = bson.NewObjectID(), c.UpdatedAt
	if err := s.repo.AddComment(ctx, c); err != nil {
		return nil, err
	}
	return s.oneComment(userID, c)
}

// UpdateComment thay toàn bộ nội dung + ảnh; bình luận của người khác trả 404
func (s *Service) UpdateComment(ctx context.Context, userID string, postID, commentID bson.ObjectID, req *CommentRequest) (*CommentResponse, error) {
	c, err := comment(userID, postID, req)
	if err != nil {
		return nil, err
	}
	c.ID = commentID
	if err := s.repo.UpdateComment(ctx, c); err != nil {
		return nil, notFound(err, ErrCommentNotFound)
	}
	return s.oneComment(userID, c)
}

// DeleteComment xoá luôn các trả lời của bình luận
func (s *Service) DeleteComment(ctx context.Context, userID string, admin bool, postID, commentID bson.ObjectID) error {
	return notFound(s.repo.DeleteComment(ctx, postID, commentID, userID, admin), ErrCommentNotFound)
}

func (s *Service) oneComment(viewer string, c *Comment) (*CommentResponse, error) {
	items, err := s.commentResponses(viewer, *c)
	if err != nil {
		return nil, err
	}
	return items[0], nil
}

// commentResponses gắn tên + ảnh người viết (bình luận và trả lời, tra 1 lần) và đếm react
func (s *Service) commentResponses(viewer string, comments ...Comment) ([]*CommentResponse, error) {
	var ids []string
	for _, c := range comments {
		ids = append(append(ids, c.UserID), ReplyUsers(c.Replies)...)
	}
	authors, err := Authors(s.repo.db, ids)
	if err != nil {
		return nil, err
	}
	items := make([]*CommentResponse, len(comments))
	for i, c := range comments {
		items[i] = replyResponse(c.Reply, authors, viewer)
		items[i].Replies = ReplyResponses(c.Replies, authors, viewer)
	}
	return items, nil
}
