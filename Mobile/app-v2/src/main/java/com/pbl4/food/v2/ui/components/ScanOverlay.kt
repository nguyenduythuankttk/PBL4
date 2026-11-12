package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Khung ngắm Trang 4 (spec 1.5, số đo mockup bump-trang-4.png ở khung-con-thieu.md).
 * [content] (ảnh camera) phủ kín khung vuông; lớp chàm 88% che phần ngoài một ô vuông bo 16dp
 * rộng [holeFraction] bề ngang khung (mockup: ô 0,78W trong khung 0,86W ≈ 0,9); 4 góc vàng tươi ở mép khung,
 * mỗi cạnh dài [cornerFraction] bề ngang khung, nét dày [cornerStroke].
 */
@Composable
fun ScanOverlay(
    modifier: Modifier = Modifier,
    holeFraction: Float = 0.9f,
    cornerFraction: Float = 0.17f,
    cornerStroke: Dp = 7.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = BumpTheme.colors
    Box(modifier.clipToBounds()) {
        content()
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val hole = w * holeFraction
            val o = (w - hole) / 2
            val radius = 16.dp.toPx()
            val mask = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, size.height))
                addRoundRect(RoundRect(o, o, o + hole, o + hole, CornerRadius(radius)))
            }
            drawPath(mask, c.indigo.copy(alpha = 0.88f))
            // 4 góc chữ L, nằm sát mép khung
            val s = cornerStroke.toPx()
            val len = w * cornerFraction
            val e = s / 2
            val h = size.height
            listOf(
                Triple(Offset(e, e), Offset(e + len, e), Offset(e, e + len)),
                Triple(Offset(w - e, e), Offset(w - e - len, e), Offset(w - e, e + len)),
                Triple(Offset(e, h - e), Offset(e + len, h - e), Offset(e, h - e - len)),
                Triple(Offset(w - e, h - e), Offset(w - e - len, h - e), Offset(w - e, h - e - len)),
            ).forEach { (corner, a, b) ->
                drawLine(c.sun, corner, a, strokeWidth = s, cap = StrokeCap.Round)
                drawLine(c.sun, corner, b, strokeWidth = s, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * 5 ô vuông xác nhận (spec 1.5): ô đã đạt tô vàng nghệ viền đen mực, ô chưa đạt chỉ viền kem. Không chữ;
 * trình đọc màn hình đọc [contentDescription] (vd "Đã chốt 3/5 khung"). Cỡ ô theo mockup: 0,12W.
 */
@Composable
fun ConfirmDots(
    confirmed: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    total: Int = 5,
    dotSize: Dp = 20.dp,
    gap: Dp = 8.dp,
) {
    val c = BumpTheme.colors
    val shape = RoundedCornerShape(dotSize * 0.14f)
    Row(
        modifier.semantics(mergeDescendants = true) { this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(total) { i ->
            val done = i < confirmed
            Box(
                Modifier
                    .size(dotSize)
                    .then(if (done) Modifier.background(c.turmeric, shape) else Modifier)
                    .handBorder(if (done) c.ink else c.paper, shape, seed = 120 + i, cornerJitter = 1.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A2526)
@Composable
private fun ScanOverlayPreview() {
    BumpTheme {
        Box(Modifier.padding(16.dp)) {
            ScanOverlay(Modifier.size(300.dp)) {
                Box(Modifier.fillMaxSize().background(BumpTheme.colors.moss), contentAlignment = Alignment.Center) {
                    FoodSticker("", size = 160.dp)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A2526)
@Composable
private fun ConfirmDotsPreview() {
    BumpTheme { ConfirmDots(3, "", Modifier.padding(16.dp), dotSize = 44.dp, gap = 16.dp) }
}
