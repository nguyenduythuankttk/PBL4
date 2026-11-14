package com.pbl4.food.v2.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R

/**
 * Font nhúng trong app (SUA-LAN-2 mục 1): KHÔNG dùng font hệ thống vì máy realme không có "sans-serif-condensed" thật
 * (chữ hiện bản rộng). Cả hai giấy phép SIL OFL 1.1, có bộ chữ tiếng Việt; bản giấy phép ở Mobile/app-v2/licenses/.
 * - Roboto Condensed (google/fonts, ofl/robotocondensed): Google Fonts chỉ phát hành dạng variable (1 file, trục
 *   wght 100–900), nên khai báo 3 độ đậm 400 / 600 / 700 từ cùng 1 file res/font/roboto_condensed.ttf.
 *   Android 8+ (API 26) dựng đúng từng độ đậm; Android 7 (API 24–25) chỉ hiện độ đậm mặc định 400.
 * - Patrick Hand 400 (res/font/patrick_hand.ttf): chữ viết tay (bưu thiếp, dấu "?", câu bài đăng, spec 1.15).
 * Tiếng Nhật: Android tự lấy font hệ thống cho chữ Nhật (Roboto Condensed không có chữ Nhật).
 */
@OptIn(ExperimentalTextApi::class)
object BumpFonts {
    private fun condensed(weight: Int) = Font(
        R.font.roboto_condensed,
        FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    )

    /** Chữ hẹp đậm cho MỌI chữ trong app: tiêu đề, nút, ô nhập, hàng, nav, nội dung. */
    val Condensed: FontFamily = FontFamily(condensed(400), condensed(600), condensed(700))

    /** Tiêu đề: header, tên món lớn, số liệu (giữ tên cũ để không đổi chỗ gọi). */
    val Title: FontFamily = Condensed

    /** Nội dung: cũng là chữ hẹp (mockup dùng chữ hẹp ở mọi nơi). */
    val Body: FontFamily = Condensed

    /** Chữ viết tay. */
    val Hand: FontFamily = FontFamily(Font(R.font.patrick_hand, FontWeight.Normal))
}

/** Thang chữ 6 cấp (spec 1.3). */
@Immutable
data class BumpTypography(
    /** 32sp, tiêu đề: tên món ở Trang 5 */
    val display: TextStyle,
    /** 22sp, tiêu đề: tiêu đề header */
    val title: TextStyle,
    /** 18sp, nội dung đậm: tên quán trong thẻ, chữ nút chính */
    val heading: TextStyle,
    /** 16sp, nội dung: mô tả, bình luận */
    val body: TextStyle,
    /** 14sp, nội dung: địa chỉ, giờ mở cửa */
    val label: TextStyle,
    /** 12sp, nội dung: thời gian, tên tab đang chọn */
    val caption: TextStyle,
)

// Dòng cao ~1,3 lần cỡ chữ và không cắt phần thừa trên/dưới dòng: dấu tiếng Việt chồng 2 tầng (ặ, ỗ, ẵ)
// không bị cắt. Spec không ghi chiều cao dòng, đây là số tự chọn.
private fun style(family: FontFamily, weight: FontWeight, size: TextUnit, lineHeight: TextUnit) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

val DefaultBumpTypography = BumpTypography(
    display = style(BumpFonts.Title, FontWeight.Bold, 32.sp, 40.sp),
    title = style(BumpFonts.Title, FontWeight.Bold, 22.sp, 28.sp),
    heading = style(BumpFonts.Body, FontWeight.SemiBold, 18.sp, 24.sp),
    body = style(BumpFonts.Body, FontWeight.Normal, 16.sp, 22.sp),
    label = style(BumpFonts.Body, FontWeight.Normal, 14.sp, 20.sp),
    caption = style(BumpFonts.Body, FontWeight.Normal, 12.sp, 16.sp),
)
