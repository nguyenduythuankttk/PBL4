package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R

/**
 * Bộ icon vẽ tay (asset-icon-A/B.png, asset-icon-dau-chan.png, GAN-TAI-NGUYEN.md): ảnh một màu đen có kênh trong suốt
 * trong res/drawable-nodpi, dùng painterResource + tint. Giá trị là mã ảnh (R.drawable) để dùng được trong enum / data class.
 * Quy tắc 0A: KHÔNG vẽ icon bằng code.
 */
object BumpIcons {
    val Home = R.drawable.ic_home
    val Compass = R.drawable.ic_compass
    val Chat = R.drawable.ic_chat
    val ChatDouble = R.drawable.ic_chat_double // tab chat: 2 bong bóng chồng nhau (lượt C)
    val Bell = R.drawable.ic_bell
    val Person = R.drawable.ic_person
    val Grid = R.drawable.ic_grid
    val Book = R.drawable.ic_book
    val Camera = R.drawable.ic_camera
    val Footprints = R.drawable.ic_footsteps
    val Bookmark = R.drawable.ic_bookmark
    val Sync = R.drawable.ic_sync
    val Menu = R.drawable.ic_menu
    val Back = R.drawable.ic_arrow_left // mũi tên nét đơn "←" như mockup (lượt C)
    val Chevron = R.drawable.ic_chevron // ">" mảnh cuối hàng (lượt C)
    val Stopwatch = R.drawable.ic_stopwatch // đồng hồ bấm giờ Trang 19 (lượt C)
    val StopwatchBlank = R.drawable.ic_stopwatch_blank // ic_stopwatch xoá kim, lòng kem: đồng hồ đếm ngược màn quét điện thoại
    val Settings = R.drawable.ic_settings
    val Heart = R.drawable.ic_heart
    val Search = R.drawable.ic_search
    val Pin = R.drawable.ic_pin
    val Clock = R.drawable.ic_clock
    val Star = R.drawable.ic_star
    val Pencil = R.drawable.ic_pencil
    val Send = R.drawable.ic_send
    val Lock = R.drawable.ic_lock
    val Mail = R.drawable.ic_mail
    val Globe = R.drawable.ic_globe
    val KeyRotate = R.drawable.ic_key_rotate
    val Stamp = R.drawable.ic_stamp
    val Warning = R.drawable.ic_warning
    val Bulb = R.drawable.ic_bulb
    val HandPhone = R.drawable.ic_hand_phone
    val Viewfinder = R.drawable.ic_viewfinder
    val Bowl = R.drawable.ic_bowl
    val Storefront = R.drawable.ic_storefront

    /** Bộ icon chỉ có ruy băng nét; đã sưu tầm / đã lưu thì nơi gọi tô màu khác. */
    @Suppress("UNUSED_PARAMETER")
    fun bookmark(filled: Boolean) = Bookmark
}

/** Dấu ">" mảnh cuối hàng (ic_chevron, lượt C). */
@Composable
fun ChevronRight(tint: Color, size: Dp = 26.dp) {
    Icon(painterResource(BumpIcons.Chevron), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}
