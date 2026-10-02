package food

type CreateRequest struct{
	Name        string   `json:"name" binding:"required,max=255"`
	Label       string  `json:"label" binding:"required,max=255"`
	SearchKey   []string `json:"search_key" binding:"required,max=255"`
	Description *string  `json:"description"`
	ImageURLs   []string `json:"image_urls" binding:"omitempty,dive,url"`
}
// Chỉ sửa field được gửi lên (con trỏ nil = giữ nguyên)
type UpdateRequest struct{
	Name        *string  `json:"name" binding:"omitempty,min=1,max=255"`
	Label       *string  `json:"label" binding:"omitempty,min=1,max=255"`
	SearchKey   []string `json:"search_key"` // không gửi = giữ nguyên, gửi [] = xoá hết
	Description *string  `json:"description"`
}
// POST /foods/:id/images: food_id lấy từ đường dẫn, người upload lấy từ token
type AddPictureRequest struct{
	URL string `json:"url" binding:"required,url"`
}
type Response struct{
	FoodID      uint     `json:"food_id" binding:"required"`
	Name        string   `json:"name" binding:"required,max=255"`
	Label       string  `json:"label" binding:"required,max=255"`
	SearchKey   []string `json:"search_key" binding:"required,max=255"`
	Description *string  `json:"description"`
	ImageURLs   []string `json:"images"`
}
type ImageResponse struct {
	ImageID   uint   `json:"image_id"`
	URL       string `json:"url"`
	IsCover   bool   `json:"is_cover"`
	SortOrder int    `json:"sort_order"`
} 
 