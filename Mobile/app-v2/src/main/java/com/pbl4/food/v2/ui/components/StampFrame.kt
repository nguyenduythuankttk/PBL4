package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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

/** Tỉ lệ ngang / dọc của ảnh khung frame_stamp_v (đo lúc cắt). */
private const val FRAME_ASPECT = 334f / 344f

/** Lòng khung trong ảnh: tỉ lệ theo bề ngang / chiều cao khung (đo lúc cắt, đã cộng 1% cho viền mềm). */
private const val INSET_X = 0.055f
private const val INSET_Y = 0.062f

/**
 * Khung tem (spec 1.5): viền răng cưa là ẢNH (frame_stamp_v, quy tắc 0A: không vẽ khung tem bằng code), giữ đúng tỉ lệ gốc
 * để răng không méo; lòng khung nền kem 4% + [content] lấp đầy phần còn lại (ảnh bên trong tự cắt theo tỉ lệ lòng khung).
 * TODO(asset): ảnh khung tạm cắt từ bump-trang-9.png, chỉ có màu vàng nghệ; [color] (miền Bắc đỏ gạch / Nam xanh rêu)
 * chưa dùng tới khi có asset-frame.png.
 */
@Composable
fun StampFrame(
    @Suppress("UNUSED_PARAMETER") color: Color,
    modifier: Modifier = Modifier,
    tilt: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.rotate(tilt).aspectRatio(FRAME_ASPECT)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = maxWidth * INSET_X, vertical = maxHeight * INSET_Y)
                .background(c.paper)
                .padding(maxWidth * 0.035f)
                .clipToBounds(),
            content = content,
        )
        Image(painterResource(R.drawable.frame_stamp_v), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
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
