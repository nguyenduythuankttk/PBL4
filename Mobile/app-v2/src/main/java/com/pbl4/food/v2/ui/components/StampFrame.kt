package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/** Ảnh khung (asset-frame.png, lưới 2×2) + tỉ lệ ngang/dọc + lòng khung (trái, trên, phải, dưới) theo tỉ lệ, đo lúc cắt. */
private class FrameSpec(val res: Int, val aspect: Float, val l: Float, val t: Float, val r: Float, val b: Float)

// K1 mới (asset-frame.png 2048², 14/11): khung dọc 590×713, khung ngang 842×671 (cạnh phải khung ngang vá bằng cạnh trái lật ngang)
private val VerticalFrame = FrameSpec(R.drawable.frame_stamp_v, 590f / 713f, 0.108f, 0.084f, 0.108f, 0.086f)
private val HorizontalFrame = FrameSpec(R.drawable.frame_stamp_h, 842f / 671f, 0.090f, 0.107f, 0.090f, 0.110f)

// Tem vàng ngang = frame_stamp_v xoay 90° theo chiều kim đồng hồ (lòng khung: trái = dưới cũ, trên = trái cũ, phải = trên cũ,
// dưới = phải cũ; đo lại lỗ trong suốt 15/11: 0,087 / 0,108 / 0,084 / 0,108)
private val HorizontalTurmericFrame = FrameSpec(R.drawable.frame_stamp_h_turmeric, 713f / 590f, 0.086f, 0.108f, 0.084f, 0.108f)

/**
 * Khung tem (spec 1.5, quy tắc 0A): viền răng cưa + nét kem bên trong là ẢNH (asset-frame.png hình 1 tem vàng nghệ dọc,
 * hình 2 tem đỏ gạch ngang), giữ đúng tỉ lệ gốc để răng không méo. [content] lấp đầy lòng khung (ảnh tự cắt theo tỉ lệ
 * lòng khung). Ảnh chọn theo hướng + [color]: dọc = vàng nghệ; ngang = đỏ gạch, riêng ngang + vàng nghệ ([color] =
 * turmeric) = tem vàng xoay 90° (Viết bài). Tem đỏ dọc chưa màn nào dùng nên chưa thêm ảnh (xoay frame_stamp_h khi cần).
 */
@Composable
fun StampFrame(
    color: Color,
    modifier: Modifier = Modifier,
    tilt: Float = 1f,
    horizontal: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val f = when {
        !horizontal -> VerticalFrame
        color == BumpTheme.colors.turmeric -> HorizontalTurmericFrame
        else -> HorizontalFrame
    }
    BoxWithConstraints(modifier.rotate(tilt).aspectRatio(f.aspect)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = maxWidth * f.l, top = maxHeight * f.t, end = maxWidth * f.r, bottom = maxHeight * f.b)
                .clipToBounds(),
            content = content,
        )
        Image(painterResource(f.res), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF3F6150, widthDp = 360, heightDp = 360)
@Composable
private fun StampFramePreview() {
    BumpTheme {
        Box(Modifier.padding(24.dp)) {
            StampFrame(BumpTheme.colors.turmeric, Modifier.width(280.dp)) {
                StallPicture(Modifier.fillMaxSize())
            }
        }
    }
}
