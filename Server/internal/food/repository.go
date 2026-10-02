package food

import (
	"errors"

	"gorm.io/gorm"
)
type Reponsitory struct{
	db *gorm.DB
}
func NewRepository(db *gorm.DB) *Reponsitory{
	return &Reponsitory{db: db}
}
func (r *Reponsitory) withImage() *gorm.DB{
	return r.db.Preload("Images",func (tx *gorm.DB) *gorm.DB{
		return tx.Order("is_cover DESC, sort_order")
	})
}
func (r *Reponsitory) find (foodID uint) (*Food, error){
	var f Food
	if err :=r.withImage().Where("food_id = ?",foodID).First(&f).Error; err !=nil {
		return nil, err
	}
	return &f, nil
}
func (r *Reponsitory) Create(food *Food) error{
	return r.db.Create(food).Error
}

func(r *Reponsitory) Update(food *Food) (error){
	return r.db.Omit("Images").Save(food).Error
}

func (r *Reponsitory) FindByID (foodID uint) (*Food, error){
	f, err := r.find(foodID)
	if (err != nil){
		return nil, err
	}
	return f, nil
}

func (r *Reponsitory) Delete (foodID uint) error{
	res := r.db.Delete(&Food{},foodID)
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}
func (r *Reponsitory) DeleteImage (foodID uint, imageID uint) error{
	return r.db.Transaction(func (tx *gorm.DB) error{
		var img FoodImage
		if err:= tx.Where("food_id = ? AND image_id = ?",foodID,imageID).First(&img).Error; err!= nil{
			return err
		}
		if err := tx.Delete(&img).Error; err!= nil {
			return err
		}
		if !img.IsCover{
			return nil
		}
		// ảnh bìa bị xoá -> ảnh có sort_order nhỏ nhất làm bìa mới
		var next FoodImage
		err:= tx.Where("food_id = ?",foodID).Order("sort_order").First(&next).Error;
		if errors.Is(err,gorm.ErrRecordNotFound){
			return nil // không còn ảnh nào
		}
		if err != nil{
			return err
		}
		return tx.Model(&next).Update("is_cover", true).Error
	})
}
func (r *Reponsitory) FoodExist(foodID uint) (bool, error) {
	var n int64
	err := r.db.Model(&Food{}).Where("food_id = ?", foodID).Count(&n).Error
	return n > 0, err
}
// số ảnh hiện có và sort_order lớn nhất (-1 nếu chưa có ảnh)
func (r *Reponsitory) ImageStats(foodID uint) (count int64, maxSort int64, err error) {
	var s struct {
		Count   int64
		MaxSort int64
	}
	err = r.db.Model(&FoodImage{}).Select("COUNT(*) AS count, COALESCE(MAX(sort_order), -1) AS max_sort").
		Where("food_id = ?", foodID).Scan(&s).Error
	return s.Count, s.MaxSort, err
}
func (r *Reponsitory) CreateImage(img *FoodImage) error {
	return r.db.Create(img).Error
}

