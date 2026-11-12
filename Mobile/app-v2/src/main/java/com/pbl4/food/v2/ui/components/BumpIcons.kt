package com.pbl4.food.v2.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * TODO(asset): icon tạm vẽ bằng code cho những icon thư viện material-icons-core không có.
 * Giai đoạn 4 thay toàn bộ icon bằng bộ icon vẽ tay (asset-icon-A/B.png, spec 2.4).
 */
object BumpIcons {
    /** La bàn (tab Khám phá) */
    val Compass: ImageVector by lazy {
        ImageVector.Builder("Compass", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = SolidColor(androidx.compose.ui.graphics.Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 12f)
                arcToRelative(9f, 9f, 0f, true, true, 18f, 0f)
                arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
                close()
            }
            path(fill = SolidColor(androidx.compose.ui.graphics.Color.Black)) {
                moveTo(15.5f, 8.5f)
                lineTo(13.4f, 13.4f)
                lineTo(8.5f, 15.5f)
                lineTo(10.6f, 10.6f)
                close()
            }
        }.build()
    }

    /** Bong bóng chat (tab Cộng đồng) */
    val Chat: ImageVector by lazy {
        ImageVector.Builder("Chat", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = SolidColor(androidx.compose.ui.graphics.Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 4.5f)
                horizontalLineTo(18f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, 2.5f)
                verticalLineTo(13f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, 2.5f)
                horizontalLineTo(10f)
                lineTo(5.5f, 19.5f)
                verticalLineTo(15.4f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2f, -2.4f)
                verticalLineTo(7f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
                close()
            }
        }.build()
    }

    /** Máy ảnh (thẻ camera ESP32 ở Trang 4) */
    val Camera: ImageVector by lazy {
        ImageVector.Builder("Camera", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = SolidColor(androidx.compose.ui.graphics.Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                // thân máy + bướu trên
                moveTo(4.5f, 7f)
                horizontalLineTo(8f)
                lineTo(9.5f, 4.5f)
                horizontalLineTo(14.5f)
                lineTo(16f, 7f)
                horizontalLineTo(19.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f)
                verticalLineTo(18f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f)
                horizontalLineTo(4.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f)
                verticalLineTo(8.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f)
                close()
                // ống kính
                moveTo(8.5f, 13f)
                arcToRelative(3.5f, 3.5f, 0f, true, true, 7f, 0f)
                arcToRelative(3.5f, 3.5f, 0f, true, true, -7f, 0f)
                close()
            }
        }.build()
    }

    private fun outline(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = SolidColor(androidx.compose.ui.graphics.Color.Black), strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
        }.build()

    /** Mẹo "Lại gần": điện thoại (Trang 7) */
    val Phone: ImageVector by lazy {
        outline("Phone") {
            moveTo(8f, 3f); horizontalLineTo(16f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f); verticalLineTo(19.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f); horizontalLineTo(8f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); verticalLineTo(4.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); close()
            moveTo(10.5f, 18f); horizontalLineTo(13.5f)
        }
    }

    /** Mẹo "Thêm đèn": bóng đèn (Trang 7) */
    val Bulb: ImageVector by lazy {
        outline("Bulb") {
            moveTo(9f, 17f); horizontalLineTo(15f)
            moveTo(10f, 20f); horizontalLineTo(14f)
            moveTo(9f, 17f); verticalLineTo(14.5f)
            curveTo(7.2f, 13.3f, 6.2f, 11.6f, 6.2f, 9.6f)
            arcToRelative(5.8f, 5.8f, 0f, false, true, 11.6f, 0f)
            curveTo(17.8f, 11.6f, 16.8f, 13.3f, 15f, 14.5f); verticalLineTo(17f)
            moveTo(12f, 1.5f); verticalLineTo(2.5f)
            moveTo(3f, 9.6f); horizontalLineTo(4f)
            moveTo(20f, 9.6f); horizontalLineTo(21f)
        }
    }

    /** Đồng hồ: bộ lọc "Đang mở" (Trang 8), giờ mở cửa (Trang 9) */
    val Clock: ImageVector by lazy {
        outline("Clock") {
            moveTo(3f, 12f)
            arcToRelative(9f, 9f, 0f, true, true, 18f, 0f)
            arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
            close()
            moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f)
        }
    }

    /** Mẹo "Cả đĩa": đĩa trong khung ngắm (Trang 7) */
    val PlateFrame: ImageVector by lazy {
        outline("PlateFrame") {
            moveTo(3f, 7f); verticalLineTo(3f); horizontalLineTo(7f)
            moveTo(17f, 3f); horizontalLineTo(21f); verticalLineTo(7f)
            moveTo(21f, 17f); verticalLineTo(21f); horizontalLineTo(17f)
            moveTo(7f, 21f); horizontalLineTo(3f); verticalLineTo(17f)
            moveTo(5.5f, 12f)
            arcToRelative(6.5f, 3f, 0f, true, true, 13f, 0f)
            arcToRelative(6.5f, 3f, 0f, true, true, -13f, 0f)
            close()
        }
    }
}
