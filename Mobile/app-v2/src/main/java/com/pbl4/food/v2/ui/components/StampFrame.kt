package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.math.floor

/**
 * Khung tem (spec 1.5): mép răng cưa, viền màu dày 3% bề ngang (tối thiểu 6dp),
 * nét kem 1dp bên trong viền, nghiêng [tilt] độ (mặc định 1°), bóng mềm lệch xuống dưới phải.
 * Răng: spec ghi bán kính 3dp, bước 8dp; đo mockup bump-trang-9.png là bán kính 0,012W, bước 0,033W của bề ngang khung
 * (~26 răng mỗi cạnh). Dùng số lớn hơn trong hai cách để giống mockup trên máy thật (13/11).
 * [color]: màu theo miền của quán (Bắc đỏ gạch, Trung vàng nghệ, Nam xanh rêu); API chưa có miền nên Trang 9 tạm vàng nghệ.
 * Bóng vẽ tay bằng Path (không dùng Modifier.shadow vì hình răng cưa lõm, Android cũ không đổ bóng được).
 */
@Composable
fun StampFrame(
    color: Color,
    modifier: Modifier = Modifier,
    tilt: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.rotate(tilt)) {
        val border = max(maxWidth * 0.03f, 6.dp)
        val tooth = max(maxWidth * 0.012f, 3.dp)
        val pitch = max(maxWidth * 0.033f, 8.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val outline = perforatedPath(size, tooth.toPx(), pitch.toPx())
                    translate(3.dp.toPx(), 4.dp.toPx()) { drawPath(outline, c.ink.copy(alpha = 0.35f)) }
                    drawPath(outline, color)
                    // nét kem 1dp giữa vùng viền
                    val inset = tooth.toPx() + border.toPx() * 0.45f
                    drawRect(
                        c.paper,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        style = Stroke(1.dp.toPx()),
                    )
                }
                .paperGrain(c.ink, seed = 401)
                .padding(tooth + border),
            content = content,
        )
    }
}

/** Hình chữ nhật [size] khoét nửa hình tròn bán kính [r] dọc 4 cạnh, bước [pitch] (chia đều cho vừa cạnh). */
internal fun perforatedPath(size: Size, r: Float, pitch: Float): Path {
    val rect = Path().apply { addRect(Rect(Offset.Zero, size)) }
    val holes = Path()
    fun along(length: Float, place: (Float) -> Offset) {
        val n = floor(length / pitch).toInt().coerceAtLeast(1)
        val step = length / n
        for (i in 0 until n) {
            val center = place(step * (i + 0.5f))
            holes.addOval(Rect(center, r))
        }
    }
    along(size.width) { Offset(it, 0f) }
    along(size.width) { Offset(it, size.height) }
    along(size.height) { Offset(0f, it) }
    along(size.height) { Offset(size.width, it) }
    return Path().apply { op(rect, holes, PathOperation.Difference) }
}

@Preview(showBackground = true, backgroundColor = 0xFF3F6150, widthDp = 360, heightDp = 360)
@Composable
private fun StampFramePreview() {
    BumpTheme {
        Box(Modifier.padding(24.dp)) {
            StampFrame(BumpTheme.colors.turmeric) {
                StallPicture(Modifier.size(260.dp))
            }
        }
    }
}
