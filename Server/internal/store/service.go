package store

import (
	"errors"
	"time"

	"github.com/nguyenduythuankttk/PBL4/server/pkg/clock"
	"github.com/google/uuid"
	"gorm.io/gorm"
)

var (
	ErrStoreNotFound = errors.New("store not found")
	ErrImageNotFound = errors.New("image not found")
)

type Service struct {
	repo *Reponsitory
}

func NewService(repo *Reponsitory) *Service {
	return &Service{repo: repo}
}
func isOpen(open, close clock.Clock, now time.Time) bool {
	cur := clock.Clock(now.Hour()*60 + now.Minute())
	if open <= close {
		return open <= cur && cur < close
	}
	return cur >= open || cur < close
}
func toResponse(st *Store) *Response {
	urls := make([]string, 0, len(st.Images))
	for _, img := range st.Images {
		urls = append(urls, img.URL)
	}
	return &Response{
		StoreID:     st.StoreID,
		PlaceID:     st.PlaceID,
		Name:        st.Name,
		Address:     st.Address,
		Phone:       st.Phone,
		ImageURLs:   urls,
		Latitude:    st.Latitude,
		Longitude:   st.Longitude,
		OpenTime:    st.OpenTime,
		CloseTime:   st.CloseTime,
		IsOpen:      isOpen(st.OpenTime, st.CloseTime, time.Now()),
		Rating:      st.Rating,
		RatingCount: st.RatingCount,
	}
}
func (svc *Service) CreateStore(req *CreateRequest) (*Response, error) {
	images := make([]StoreImage, 0, len(req.ImageURLs))
	for i, url := range req.ImageURLs {
		images = append(images, StoreImage{URL: url, IsCover: i == 0, SortOrder: i})
	}
	st := &Store{
		PlaceID:     req.PlaceID,
		Name:        req.Name,
		Address:     req.Address,
		Phone:       req.Phone,
		Images:      images,
		Latitude:    *req.Latitude,
		Longitude:   *req.Longitude,
		Rating:      0,
		RatingCount: 0,
		CloseTime:   *req.CloseTime,
		OpenTime:    *req.OpenTime,
	}
	err := svc.repo.Create(st)
	if err != nil {
		return nil, err
	}
	return toResponse(st), nil
}
func toImageResponse(img *StoreImage) ImageResponse {
	return ImageResponse{
		ImageID:   img.ImageID,
		URL:       img.URL,
		IsCover:   img.IsCover,
		SortOrder: img.SortOrder,
	}
}
func(svc *Service) findStore(storeid uint) (*Store,error){
	st, err := svc.repo.FindByID(storeid)
	if (errors.Is(err,gorm.ErrRecordNotFound)) {
		return nil, err
	}
	return  st, nil
} 
func (svc *Service) ensureStore(storeID uint) error{ // ktra store co ton tai
	b, err := svc.repo.StoreExist(storeID)
	if (err != nil) {
		return err
	}
	if b == false{
		return ErrStoreNotFound
	}
	return nil
}
func (svc *Service) GetStore(storeID uint) (*Response,error){
	st, err := svc.findStore(storeID)
	if (err != nil) {
		return nil,err
	}
	return toResponse(st), nil
}
func (svc *Service) ListStore (q ListQuery) (*ListResponse, error){
	store, total, err := svc.repo.List(q.Q, (q.Page-1)*q.Size , q.Size)
	if err != nil{
		return nil,err
	}
	if total == 0 {
		return nil,ErrStoreNotFound;
	}
	item := make([]Response, total)
	for i := range total{
		item[i] = *toResponse(&store[i])
	}
	return &ListResponse{
		Items: item,
		Total: total,
		Page: q.Page,
		Size: q.Size,
	},nil
}

func (svc *Service) UpdateStore(id uint, req *UpdateRequest) (*Response, error) {
	st, err := svc.findStore(id)
	if err != nil {
		return nil, err
	}
	if req.PlaceID != nil {
		st.PlaceID = req.PlaceID
	}
	if req.Name != nil {
		st.Name = *req.Name
	}
	if req.Address != nil {
		st.Address = *req.Address
	}
	if req.Phone != nil {
		st.Phone = req.Phone
	}
	if req.Latitude != nil {
		st.Latitude = *req.Latitude
	}
	if req.Longitude != nil {
		st.Longitude = *req.Longitude
	}
	if req.OpenTime != nil {
		st.OpenTime = *req.OpenTime
	}
	if req.CloseTime != nil {
		st.CloseTime = *req.CloseTime
	}
	if err := svc.repo.Update(st); err != nil {
		return nil, err
	}
	return toResponse(st), nil
}
func (svc *Service) DeleteStore(id uint) error {
	err := svc.repo.DeleteStore(id)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrStoreNotFound
	}
	return err
}

func (svc *Service) ListImages(storeID uint) ([]ImageResponse, error) {
	if err := svc.ensureStore(storeID); err != nil {
		return nil, err
	}
	images, err := svc.repo.ListImage(storeID)
	if err != nil {
		return nil, err
	}
	res := make([]ImageResponse, len(images))
	for i := range images {
		res[i] = toImageResponse(&images[i])
	}
	return res, nil
}
func (svc *Service) AddImages(storeID uint, uploaderID uuid.UUID, req *AddImagesRequest) ([]ImageResponse, error) {
	if err := svc.ensureStore(storeID); err != nil {
		return nil, err
	}
	count, maxSort, err := svc.repo.ImageStats(storeID)
	if err != nil {
		return nil, err
	}
	images := make([]StoreImage, 0, len(req.URLs))
	for i, url := range req.URLs {
		images = append(images, StoreImage{
			StoreID:    storeID,
			UploaderID: &uploaderID,
			URL:        url,
			IsCover:    count == 0 && i == 0,
			SortOrder:  int(maxSort) + 1 + i,
		})
	}
	if err := svc.repo.CreateImage(images); err != nil {
		return nil, err
	}
	res := make([]ImageResponse, len(images))
	for i := range images {
		res[i] = toImageResponse(&images[i])
	}
	return res, nil
}

func (svc *Service) DeleteImage(storeID, imageID uint) error {
	err := svc.repo.DeleteImage(storeID, imageID)
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return ErrImageNotFound
	}
	return err
}