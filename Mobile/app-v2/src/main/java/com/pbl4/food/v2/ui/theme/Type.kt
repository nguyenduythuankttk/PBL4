package com.pbl4.food.v2.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Hai vai trò font (spec 1.3). Font chọn phải: giấy phép OFL, có bộ chữ tiếng Việt,
 * hiển thị đúng "Bún bò Huế · Đặc sản · ắ ẵ ặ ỗ ữ ỳ". Tiếng Nhật để Android tự lấy font hệ thống.
 */
object BumpFonts {
    // TODO(font): nhóm chưa chọn font. Chép file .ttf vào res/font/ rồi thay 2 dòng dưới, ví dụ:
    //   val Title = FontFamily(Font(R.font.<ten_font_tieu_de>, FontWeight.Black))
    /**
     * Tiêu đề: chữ in đậm, hẹp (mockup Trang 5). Dùng cho header, tên món lớn, số liệu.
     * Tạm dùng font hẹp có sẵn trên Android ("sans-serif-condensed", có tiếng Việt), không cần file font.
     */
    val Title: FontFamily = FontFamily(
        Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
        Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Black),
    )

    /** Nội dung: sans-serif đậm bo tròn. Dùng cho mọi chữ còn lại. */
    val Body: FontFamily = FontFamily.SansSerif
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
    display = style(BumpFonts.Title, FontWeight.Black, 32.sp, 40.sp),
    title = style(BumpFonts.Title, FontWeight.Black, 22.sp, 28.sp),
    heading = style(BumpFonts.Body, FontWeight.Bold, 18.sp, 24.sp),
    body = style(BumpFonts.Body, FontWeight.Medium, 16.sp, 22.sp),
    label = style(BumpFonts.Body, FontWeight.Medium, 14.sp, 20.sp),
    caption = style(BumpFonts.Body, FontWeight.Medium, 12.sp, 16.sp),
)
