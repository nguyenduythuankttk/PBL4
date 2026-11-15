package com.pbl4.food.v2.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 7 màu của BUMP (spec 1.14, đo từ mockup; thay bảng 1.2). Không thêm màu nào khác, kể cả xám, trắng thuần, đen thuần.
 * Giữ trùng res/values/themes.xml (màu nền cửa sổ trước khi Compose vẽ).
 */
@Immutable
data class BumpColors(
    /** Đỏ gạch: khối header trái, thẻ nhấn mạnh, cảnh báo dị ứng, phần tô thanh đo */
    val brick: Color,
    /** Vàng nghệ: khối header giữa, nút chính, thẻ quán, viền tem miền Trung */
    val turmeric: Color,
    /** Vàng tươi: icon đang chọn, 4 góc khung ngắm, ngôi sao */
    val sun: Color,
    /** Xanh rêu: khối header phải, nền logo, nền Hồ sơ / Thẻ quán */
    val moss: Color,
    /** Kem giấy dó: nền trang, ô nhập, viền sticker, chữ trên nền tối */
    val paper: Color,
    /** Chàm tối: nền bản đồ, nền camera, thanh điều hướng */
    val indigo: Color,
    /** Đen mực: nét viền vẽ tay, chữ trên nền sáng */
    val ink: Color,
) {
    /**
     * Màu chữ / icon đặt trên nền [background].
     * Nền sáng (kem, vàng nghệ, vàng tươi) dùng đen mực; nền tối (đỏ gạch, xanh rêu, chàm, đen mực) dùng kem.
     * Chữ kem trên vàng nghệ chỉ đạt 2,05:1 nên bị cấm (spec 1.14, đo từ mockup; thay bảng 1.2), dù ảnh Gemini vẽ chữ kem trên khối vàng.
     */
    fun contentOn(background: Color): Color = when (background) {
        brick, moss, indigo, ink -> paper
        else -> ink
    }
}

val DefaultBumpColors = BumpColors(
    brick = Color(0xFFA03B31),
    turmeric = Color(0xFFDC9C2B),
    sun = Color(0xFFECBA3D),
    moss = Color(0xFF3F6150),
    paper = Color(0xFFF3EEE0),
    indigo = Color(0xFF1A2526),
    ink = Color(0xFF141A1B),
)
