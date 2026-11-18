package food

type CreateRequest struct {
	Name        string   `json:"name" binding:"required,max=255"`
	Label       string   `json:"label" binding:"required,max=255"`
	SearchKey   []string `json:"search_key" binding:"required,max=255"`
	Description *string  `json:"description"`
	ImageURLs   []string `json:"image_urls" binding:"required,min=1,dive,url"`
	Sizes       []string `json:"sizes" binding:"required,min=1,unique,dive,required"`
}

type UpdateRequest struct {
	Name        *string  `json:"name" binding:"omitempty,min=1,max=255"`
	Label       *string  `json:"label" binding:"omitempty,min=1,max=255"`
	SearchKey   []string `json:"search_key"`
	Description *string  `json:"description"`
}

type AddPictureRequest struct {
	URL string `json:"url" binding:"required,url"`
}
type Response struct {
	FoodID      uint     `json:"food_id" binding:"required"`
	Name        string   `json:"name" binding:"required,max=255"`
	Label       string   `json:"label" binding:"required,max=255"`
	SearchKey   []string `json:"search_key" binding:"required,max=255"`
	Description *string  `json:"description"`
	ImageURLs   []string `json:"images"`
	Sizes       []string `json:"sizes"`

	// Đa ngôn ngữ (N2). name / description ở trên theo tiếng đã chọn, lùi về vi theo từng trường;
	// ?lang=all thì name / description là bản vi và có thêm names, descriptions, reviewed.
	NameVI         string   `json:"name_vi"`
	Lang           string   `json:"lang"` // tiếng của name; khác tiếng đã chọn = chưa có bản dịch
	Region         *string  `json:"region"`
	Vegetarian     *string  `json:"vegetarian"`
	Allergens      []string `json:"allergens"`
	Ingredients    any      `json:"ingredients"` // []string; ?lang=all: {"vi":[…],"en":[…]}
	AvailableLangs []string `json:"available_langs"`

	Names        map[string]string  `json:"names,omitempty"`
	Descriptions map[string]*string `json:"descriptions,omitempty"`
	Reviewed     map[string]bool    `json:"reviewed,omitempty"`
}
type ImageResponse struct {
	ImageID   uint   `json:"image_id"`
	URL       string `json:"url"`
	IsCover   bool   `json:"is_cover"`
	SortOrder int    `json:"sort_order"`
}

type ListQuery struct {
	Page int    `form:"page,default=1" binding:"min=1,max=1000000"`
	Size int    `form:"size,default=20" binding:"min=1,max=30"`
	Q    string `form:"q" binding:"max=255"`
	// web admin: món còn thiếu bản dịch (en / ja chưa có) hoặc có ja nhưng chưa duyệt
	Missing string `form:"missing" binding:"omitempty,oneof=en ja ja_unreviewed"`
}

type ListResponse struct {
	Items []Response `json:"items"`
	Total int64      `json:"total"`
	Page  int        `json:"page"`
	Size  int        `json:"size"`
}
