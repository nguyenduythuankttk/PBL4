package food

import (
	"errors"
	"strings"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

var (
	ErrFoodNotFound  = errors.New("food not found")
	ErrImageNotFound = errors.New("image not found")
	ErrUnknownSize   = errors.New("unknown size")
	ErrLastImage     = errors.New("cannot delete the last image of a food")
)

type Service struct {
	repo *Reponsitory
}

func NewService(repo *Reponsitory) *Service {
	return &Service{repo: repo}
}

func toResponse(f *Food) *Response {
	urls := make([]string, 0, len(f.Images))
	for _, img := range f.Images {
		urls = append(urls, img.URL)
	}
	sizes := make([]string, 0, len(f.Variants))
	for _, v := range f.Variants {
		sizes = append(sizes, v.SizeCode)
	}
	return &Response{
		FoodID:      f.FoodID,
		Name:        f.Name,
		Label:       f.Label,
		SearchKey:   f.SearchKey,
		Description: f.Description,
		ImageURLs:   urls,
		Sizes:       sizes,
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

func (svc *Service) find(id uint) (*Food, error) {
	f, err := svc.repo.FindByID(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, ErrFoodNotFound
	}
	return f, err
}

func (svc *Service) CreateFood(req *CreateRequest) (*Response, error) {
	images := make([]FoodImage, 0, len(req.ImageURLs))
	for i, url := range req.ImageURLs {
		images = append(images, FoodImage{URL: url, IsCover: i == 0, SortOrder: i})
	}
	variants := make([]FoodVariant, 0, len(req.Sizes))
	for _, code := range req.Sizes {
		variants = append(variants, FoodVariant{SizeCode: code})
	}
	f := &Food{
		Name:        req.Name,
		Label:       req.Label,
		SearchKey:   req.SearchKey,
		Description: req.Description,
		Images:      images,
		Variants:    variants,
	}
	if err := svc.repo.Create(f); err != nil {
		if errors.Is(err, gorm.ErrForeignKeyViolated) {
			return nil, ErrUnknownSize
		}
		return nil, err
	}
	return toResponse(f), nil
}

func (svc *Service) ListSizes() ([]Size, error) {
	return svc.repo.ListSizes()
}

func (svc *Service) GetFood(id uint) (*Response, error) {
	f, err := svc.find(id)
	if err != nil {
		return nil, err
	}
	return toResponse(f), nil
}

func (svc *Service) ListFoods(q ListQuery) (*ListResponse, error) {
	foods, total, err := svc.repo.List(strings.TrimSpace(q.Q), (q.Page-1)*q.Size, q.Size)
	if err != nil {
		return nil, err
	}
	items := make([]Response, len(foods))
	for i := range foods {
		items[i] = *toResponse(&foods[i])
	}
	return &ListResponse{Items: items, Total: total, Page: q.Page, Size: q.Size}, nil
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

	if err := svc.repo.Update(f); err != nil {
		return nil, err
	}
	return toResponse(f), nil
}

func (svc *Service) DeleteFood(id uint) error {
	err := svc.repo.Delete(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrFoodNotFound
	}
	return err
}

func (svc *Service) ensureFood(foodID uint) error {
	ok, err := svc.repo.FoodExist(foodID)
	if err != nil {
		return err
	}
	if !ok {
		return ErrFoodNotFound
	}
	return nil
}

func (svc *Service) ListImages(foodID uint) ([]ImageResponse, error) {
	if err := svc.ensureFood(foodID); err != nil {
		return nil, err
	}
	images, err := svc.repo.ListImages(foodID)
	if err != nil {
		return nil, err
	}
	res := make([]ImageResponse, len(images))
	for i := range images {
		res[i] = *toImageResponse(&images[i])
	}
	return res, nil
}

func (svc *Service) AddPicture(foodID uint, uploaderID uuid.UUID, req *AddPictureRequest) (*ImageResponse, error) {
	if err := svc.ensureFood(foodID); err != nil {
		return nil, err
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
