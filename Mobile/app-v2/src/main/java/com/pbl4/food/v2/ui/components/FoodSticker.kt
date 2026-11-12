package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Sticker món (spec 1.5): ảnh tròn, viền kem 4dp, bóng mềm.
 * [untried] = món chưa thử: mất màu + mờ 45%, làm bằng code, không cần file riêng.
 * [painter] null: TODO(asset) chưa có sticker vẽ tay của 30 món, tạm vẽ một tô bằng code.
 */
@Composable
fun FoodSticker(
    contentDescription: String,
    modifier: Modifier = Modifier,
    painter: Painter? = null,
    size: Dp = 200.dp,
    untried: Boolean = false,
) {
    val c = BumpTheme.colors
    Box(
        modifier
            .size(size)
            .alpha(if (untried) 0.45f else 1f)
            .shadow(size / 20, CircleShape, ambientColor = c.ink, spotColor = c.ink)
            .clip(CircleShape)
            .background(c.paper)
            .border(4.dp, c.paper, CircleShape)
            .padding(4.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        if (painter != null) {
            Image(
                painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (untried) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            PlaceholderBowl(Modifier.fillMaxSize().clip(CircleShape))
        }
    }
}

/** TODO(asset): tô tạm vẽ bằng 7 màu, thay bằng sticker vẽ tay (asset-food-1..5.png). */
@Composable
private fun PlaceholderBowl(modifier: Modifier) {
    val c = BumpTheme.colors
    Canvas(modifier.background(c.turmeric)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.02f, cap = StrokeCap.Round)
        // nước dùng (đỏ gạch) + rau (xanh rêu) + sợi bún (kem)
        val brothRect = Rect(Offset(w * 0.18f, h * 0.38f), Size(w * 0.64f, h * 0.18f))
        drawOval(c.brick, brothRect.topLeft, brothRect.size)
        listOf(0.34f to 0.44f, 0.5f to 0.42f, 0.62f to 0.47f, 0.42f to 0.5f).forEach { (x, y) ->
            drawCircle(c.moss, radius = w * 0.04f, center = Offset(w * x, h * y))
        }
        repeat(3) { i ->
            val y = h * (0.45f + i * 0.025f)
            drawLine(c.paper, Offset(w * 0.28f, y), Offset(w * 0.72f, y + h * 0.01f), strokeWidth = w * 0.012f, cap = StrokeCap.Round)
        }
        // thân tô (kem, viền đen mực)
        val bowl = Path().apply {
            moveTo(w * 0.16f, h * 0.47f)
            quadraticTo(w * 0.5f, h * 1.02f, w * 0.84f, h * 0.47f)
            quadraticTo(w * 0.5f, h * 0.6f, w * 0.16f, h * 0.47f)
            close()
        }
        drawPath(bowl, c.paper)
        drawPath(bowl, c.ink, style = stroke)
        drawOval(c.ink, brothRect.topLeft, brothRect.size, style = stroke)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A2526)
@Composable
private fun FoodStickerPreview() {
    BumpTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FoodSticker("Bún bò Huế", size = 120.dp)
            FoodSticker("Bún bò Huế", size = 120.dp, untried = true)
        }
    }
}
