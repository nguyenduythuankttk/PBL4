package food

import (
	"errors"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

var (
	ErrFoodNotFound  = errors.New("food not found")
	ErrImageNotFound = errors.New("image not found")
)

type Service struct{
	repo *Reponsitory
}
func NewService (repo *Reponsitory) *Service{
	return &Service{repo: repo}
}

func toResponse(f *Food) *Response {
	urls := make([]string, 0, len(f.Images))
	for _, img := range f.Images {
		urls = append(urls, img.URL)
	}
	return &Response{
		FoodID:      f.FoodID,
		Name:        f.Name,
		Label:       f.Label,
		SearchKey:   f.SearchKey,
		Description: f.Description,
		ImageURLs:   urls,
	}
}

func toImageResponse(img *FoodImage) *ImageResponse {
	return &ImageResponse{
		ImageID:   img.ImageID,
		URL:       img.URL,
		IsCover:   img.IsCover,
		SortOrder: img.SortOrder,
	}
}

// find đổi lỗi của gorm thành lỗi của module để handler trả 404
func (svc *Service) find(id uint) (*Food, error) {
	f, err := svc.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrFoodNotFound
	}
	return f, err
}

// label trùng -> gorm.ErrDuplicatedKey (main.go bật TranslateError) -> handler trả 409
func (svc *Service) CreateFood(req *CreateRequest) (*Response, error) {
	images := make([]FoodImage, 0, len(req.ImageURLs))
	for i, url := range req.ImageURLs {
		images = append(images, FoodImage{URL: url, IsCover: i == 0, SortOrder: i})
	}
	f := &Food{
		Name:        req.Name,
		Label:       req.Label,
		SearchKey:   req.SearchKey,
		Description: req.Description,
		Images:      images,
	}
	if err := svc.repo.Create(f); err != nil {
		return nil, err
	}
	return toResponse(f), nil
}

func (svc *Service) GetFood(id uint) (*Response, error) {
	f, err := svc.find(id)
	if err != nil {
		return nil, err
	}
	return toResponse(f), nil
}

func (svc *Service) UpdateFood(id uint, req *UpdateRequest) (*Response, error) {
	f, err := svc.find(id)
	if err != nil {
		return nil, err
	}
	if req.Name != nil {
		f.Name = *req.Name
	}
	if req.Label != nil {
		f.Label = *req.Label
	}
	if req.SearchKey != nil {
		f.SearchKey = req.SearchKey
	}
	if req.Description != nil {
		f.Description = req.Description
	}

	// label trùng món khác -> gorm.ErrDuplicatedKey -> handler trả 409
	if err := svc.repo.Update(f); err != nil {
		return nil, err
	}
	return toResponse(f), nil
}

// Ảnh của món tự xoá theo nhờ khoá ngoài ON DELETE CASCADE (khai báo ở Food.Images)
func (svc *Service) DeleteFood(id uint) error {
	err := svc.repo.Delete(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrFoodNotFound
	}
	return err
}

// Ảnh mới xếp sau ảnh cuối; món chưa có ảnh thì ảnh này làm ảnh bìa
func (svc *Service) AddPicture(foodID uint, uploaderID uuid.UUID, req *AddPictureRequest) (*ImageResponse, error) {
	ok, err := svc.repo.FoodExist(foodID)
	if err != nil {
		return nil, err
	}
	if !ok {
		return nil, ErrFoodNotFound
	}
	count, maxSort, err := svc.repo.ImageStats(foodID)
	if err != nil {
		return nil, err
	}
	img := &FoodImage{
		FoodID:     foodID,
		UploaderID: &uploaderID,
		URL:        req.URL,
		IsCover:    count == 0,
		SortOrder:  int(maxSort) + 1,
	}
	if err := svc.repo.CreateImage(img); err != nil {
		return nil, err
	}
	return toImageResponse(img), nil
}

func (svc *Service) DeleteImage(foodID, imageID uint) error {
	err := svc.repo.DeleteImage(foodID, imageID)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrImageNotFound
	}
	return err
}
