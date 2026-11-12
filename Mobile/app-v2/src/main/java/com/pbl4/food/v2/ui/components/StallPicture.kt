package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * TODO(asset): tranh quán vẽ tay (xe đẩy, gánh hàng, ghế nhựa, spec 2 mục minh họa 2–4). Tạm vẽ mái hiên sọc
 * + quầy + 2 ghế nhựa đỏ bằng code. Dùng ở thẻ quán Trang 8 và làm ảnh mặc định trong khung tem Trang 9 khi quán chưa có ảnh (spec 1.5).
 */
@Composable
fun StallPicture(modifier: Modifier) {
    val c = BumpTheme.colors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        // mái hiên sọc vàng nghệ / kem
        val roofTop = h * 0.08f
        val roofBottom = h * 0.34f
        val stripes = 5
        for (i in 0 until stripes) {
            val x0 = w * 0.04f + (w * 0.92f) * i / stripes
            val x1 = w * 0.04f + (w * 0.92f) * (i + 1) / stripes
            val p = Path().apply {
                moveTo(x0 + w * 0.04f, roofTop); lineTo(x1 + w * 0.04f, roofTop)
                lineTo(x1, roofBottom); lineTo(x0, roofBottom); close()
            }
            drawPath(p, if (i % 2 == 0) c.turmeric else c.paper)
            drawPath(p, c.ink, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        }
        // cột
        drawLine(c.ink, Offset(w * 0.1f, roofBottom), Offset(w * 0.1f, h * 0.9f), stroke * 1.4f)
        drawLine(c.ink, Offset(w * 0.86f, roofBottom), Offset(w * 0.86f, h * 0.9f), stroke * 1.4f)
        // quầy xanh rêu
        drawRect(c.moss, Offset(w * 0.12f, h * 0.55f), Size(w * 0.72f, h * 0.22f))
        drawRect(c.ink, Offset(w * 0.12f, h * 0.55f), Size(w * 0.72f, h * 0.22f), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        // nồi bốc khói
        drawCircle(c.paper, radius = h * 0.08f, center = Offset(w * 0.35f, h * 0.5f))
        drawLine(c.paper.copy(alpha = 0.7f), Offset(w * 0.33f, h * 0.42f), Offset(w * 0.37f, h * 0.36f), stroke, StrokeCap.Round)
        // 2 ghế nhựa đỏ thấp
        listOf(0.22f, 0.66f).forEach { x ->
            drawRect(c.brick, Offset(w * x, h * 0.8f), Size(w * 0.14f, h * 0.05f))
            drawLine(c.brick, Offset(w * (x + 0.02f), h * 0.85f), Offset(w * (x + 0.02f), h * 0.95f), stroke * 1.5f)
            drawLine(c.brick, Offset(w * (x + 0.12f), h * 0.85f), Offset(w * (x + 0.12f), h * 0.95f), stroke * 1.5f)
        }
    }
}
