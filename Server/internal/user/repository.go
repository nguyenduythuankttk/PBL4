package user

import (
	"github.com/google/uuid"
	"gorm.io/gorm"
)

type Repository struct {
	db *gorm.DB
}

func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

func (r *Repository) Create(u *User) error {
	return r.db.Create(u).Error
}

func (r *Repository) Delete(id uuid.UUID) error {
	result := r.db.Delete(&User{}, "user_id = ?", id)
	if result.Error != nil {
		return result.Error
	}
	if result.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
func (r *Repository) FindByID(id uuid.UUID) (*User, error) {
	var u User
	if err := r.db.First(&u, "user_id = ?", id).Error; err != nil {
		return nil, err
	}
	return &u, nil
}
func (r *Repository) FindByEmail(email string) (*User, error) {
	var u User
	if err := r.db.First(&u, "email = ?", email).Error; err != nil {
		return nil, err
	}
	return &u, nil
}
// EmailTaken: email đã thuộc user khác chưa. Unscoped vì user đã xoá mềm vẫn giữ
// email trong unique index, không kiểm tra thì insert sẽ lỗi trùng.
func (r *Repository) EmailTaken(email string, exceptID uuid.UUID) (bool, error) {
	var n int64
	err := r.db.Unscoped().Model(&User{}).Where("email = ? AND user_id <> ?", email, exceptID).Count(&n).Error
	return n > 0, err
}
func (r *Repository) PhoneTaken(phone string, exceptID uuid.UUID) (bool, error) {
	var n int64
	err := r.db.Unscoped().Model(&User{}).Where("phone = ? AND user_id <> ?", phone, exceptID).Count(&n).Error
	return n > 0, err
}
func (r *Repository) Update(u *User) error {
	return r.db.Save(u).Error
}
