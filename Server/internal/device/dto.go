package device
import (
	"time"
)
type CreateRequest struct{
	Key string `json:"key" binding:"required, max=300"`
	ShareExp time.Duration `json:"share_exp"`
}
type UpdateDevice struct{
	Key *string `json:"key" binding:"required, max=300"`
	ShareExp *time.Duration`json:"share_exp"`
}
