package com.pbl4.food.v2.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Khoảng cách (spec 1.4). Mọi số đo là bội số của [grid] = 4dp. */
@Immutable
data class BumpDimens(
    val grid: Dp = 4.dp,
    /** Lề trái/phải của màn */
    val screenPadding: Dp = 16.dp,
    /** Khoảng giữa các khối */
    val blockGap: Dp = 12.dp,
    /** Vùng chạm tối thiểu */
    val touchTarget: Dp = 48.dp,
    /** Nét viền vẽ tay: 2dp đen mực */
    val handStroke: Dp = 2.dp,
    /** Độ rung của nét vẽ tay: 0,5–1dp */
    val handJitterMin: Dp = 0.5.dp,
    val handJitterMax: Dp = 1.dp,
    /** Vân giấy phủ trên mọi nền màu: độ mờ 6–10% */
    val paperGrainAlphaMin: Float = 0.06f,
    val paperGrainAlphaMax: Float = 0.10f,
)

/** Bo góc (spec 1.4): thẻ 16dp, nút 14dp, ô nhỏ 10dp. */
@Immutable
data class BumpShapes(
    val card: CornerBasedShape = RoundedCornerShape(16.dp),
    val button: CornerBasedShape = RoundedCornerShape(14.dp),
    val small: CornerBasedShape = RoundedCornerShape(10.dp),
)
