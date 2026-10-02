// Package httpx gom các hàm handler dùng chung.
package httpx

import (
	"net/http"
	"strconv"

	"github.com/gin-gonic/gin"
)

// ParseID đọc id dạng số dương trên đường dẫn; sai thì tự trả 400 và báo false
func ParseID(c *gin.Context, name string) (uint, bool) {
	id, err := strconv.ParseUint(c.Param(name), 10, 64)
	if err != nil || id == 0 {
		c.JSON(http.StatusBadRequest, gin.H{"error": "invalid " + name})
		return 0, false
	}
	return uint(id), true
}
