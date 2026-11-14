package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Phần trăm hiển thị: 0,87 -> 87. Dưới 1% vẫn hiện 0. */
fun percentOf(confidence: Float): Int = (confidence * 100).roundToInt().coerceIn(0, 100)

/**
 * Con dấu phần trăm (spec 1.5): tròn vàng nghệ, chữ đen mực, nghiêng nhẹ như đóng dấu tay.
 * [text] đã định dạng sẵn từ strings.xml (vd "87%"), [contentDescription] đọc cho trình đọc màn hình.
 */
@Composable
fun PercentStamp(text: String, contentDescription: String, modifier: Modifier = Modifier, size: Dp = 64.dp, seed: Int = 41) {
    val c = BumpTheme.colors
    Box(
        modifier
            .size(size)
            .rotate(-6f)
            .background(c.turmeric, CircleShape)
            .paperGrain(c.ink, seed = seed)
            .handBorder(c.ink, CircleShape, seed = seed)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BumpTheme.typography.heading, color = c.contentOn(c.turmeric))
    }
}

/** Con dấu "đã nhận diện": vòng răng cưa đỏ gạch, dấu tích kem (góc trái vùng ảnh Trang 5). TODO(asset): seal_check (Gemini lượt D) thay con dấu vẽ code. */
@Composable
fun VerifiedSeal(contentDescription: String, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val c = BumpTheme.colors
    Box(
        modifier
            .size(size)
            .rotate(-10f)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.toPx() / 2, size.toPx() / 2)
            val outer = size.toPx() / 2
            val teeth = 16
            val seal = Path().apply {
                for (i in 0 until teeth * 2) {
                    val r = if (i % 2 == 0) outer else outer * 0.86f
                    val a = Math.PI * i / teeth
                    val p = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(seal, c.brick)
            drawCircle(c.paper, radius = outer * 0.68f, center = center, style = Stroke(width = 1.5.dp.toPx()))
        }
        Icon(Icons.Filled.Check, contentDescription = null, tint = c.paper, modifier = Modifier.size(size * 0.5f))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3EEE0)
@Composable
private fun StampsPreview() {
    BumpTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PercentStamp("87%", "")
            VerifiedSeal("")
        }
    }
}
