package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Viền vẽ tay (spec 1.4, cập nhật 12/11): nét TRƠN, không rung lượn sóng.
 * Cảm giác vẽ tay chỉ đến từ 2 điều, cố định theo [seed] nên không "nhảy" khi vẽ lại:
 * - 4 góc bo lệch nhau một chút: mỗi góc cộng/trừ ngẫu nhiên tới [cornerJitter] (mặc định ±2dp);
 * - độ dày nét lệch nhẹ quanh [width]: 2,5dp ± 0,3dp (tức 2,2–2,8dp).
 * Nét nằm trọn bên trong vùng của thành phần.
 */
fun Modifier.handBorder(
    color: Color,
    shape: Shape = RoundedCornerShape(16.dp),
    seed: Int = 0,
    width: Dp = 2.5.dp,
    cornerJitter: Dp = 2.dp,
): Modifier = drawWithCache {
    val random = Random(seed)
    // độ dày trong khoảng width ± 12% (2,5dp -> 2,2–2,8dp)
    val strokePx = width.toPx() * (0.88f + random.nextFloat() * 0.24f)
    val inset = strokePx / 2
    val inner = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f))
    val jitterPx = cornerJitter.toPx()
    fun jitter(r: CornerRadius): CornerRadius {
        val d = (random.nextFloat() * 2f - 1f) * jitterPx
        val v = (r.x + d).coerceAtLeast(0f)
        return CornerRadius(v, v)
    }
    val path = when (val outline = shape.createOutline(inner, layoutDirection, this)) {
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        is Outline.Rounded -> {
            val r = outline.roundRect
            Path().apply {
                addRoundRect(
                    RoundRect(
                        r.left, r.top, r.right, r.bottom,
                        topLeftCornerRadius = jitter(r.topLeftCornerRadius),
                        topRightCornerRadius = jitter(r.topRightCornerRadius),
                        bottomRightCornerRadius = jitter(r.bottomRightCornerRadius),
                        bottomLeftCornerRadius = jitter(r.bottomLeftCornerRadius),
                    ),
                )
            }
        }
        is Outline.Generic -> outline.path
    }.apply { translate(Offset(inset, inset)) }
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    onDrawWithContent {
        drawContent()
        drawPath(path, color, style = stroke)
    }
}

/**
 * Vân giấy: hạt nhỏ rải đều, vẽ trên nền và dưới nội dung (spec 1.4: độ mờ 6–10%).
 * Trên nền sáng dùng hạt đen mực, trên nền tối dùng hạt kem.
 */
fun Modifier.paperGrain(color: Color, alpha: Float = 0.08f, seed: Int = 7): Modifier = drawWithCache {
    val cell = 6.dp.toPx()
    val random = Random(seed)
    val count = ((size.width * size.height) / (cell * cell)).toInt().coerceAtMost(20_000)
    val points = List(count) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) }
    val dot = 1.2.dp.toPx()
    onDrawBehind {
        drawPoints(points, PointMode.Points, color.copy(alpha = alpha), strokeWidth = dot, cap = StrokeCap.Round)
    }
}
