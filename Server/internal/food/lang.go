package food

// Chọn ngôn ngữ cho request (HOP-DONG-DA-NGON-NGU mục 4.1). Tách riêng để N8 (gợi ý quán) dùng trước khi N2 vào;
// N2 dùng lại file này cho GET /foods, /foods/:id.

import (
	"slices"
	"strings"

	"github.com/gin-gonic/gin"
)

const (
	LangVI  = "vi"
	LangAll = "all" // ?lang=all: trả đủ 3 tiếng (kiosk, web admin)
)

// Langs: tiếng server lưu được, theo thứ tự hiện trên web admin
var Langs = []string{"vi", "en", "ja"}

func isLang(s string) bool { return slices.Contains(Langs, s) }

// PickLang: ?lang= thắng Accept-Language, rồi mới tới vi. Mã lạ coi như vi, không báo lỗi.
// Accept-Language lấy mã đầu tiên khớp vi|en|ja theo thứ tự viết, bỏ qua q= (app chỉ gửi 1 mã).
func PickLang(c *gin.Context) string {
	if q, ok := c.GetQuery("lang"); ok {
		q = strings.ToLower(strings.TrimSpace(q))
		if q == LangAll || isLang(q) {
			return q
		}
		return LangVI
	}
	for _, part := range strings.Split(c.GetHeader("Accept-Language"), ",") {
		tag := strings.TrimSpace(strings.SplitN(part, ";", 2)[0])
		if code := strings.ToLower(strings.SplitN(tag, "-", 2)[0]); isLang(code) {
			return code
		}
	}
	return LangVI
}
