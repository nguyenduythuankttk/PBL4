package com.pbl4.food.v2.ui.stores

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.common.RemoteImage
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIconButton
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StallPicture
import com.pbl4.food.v2.ui.components.StampFrame
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.math.roundToInt

/** Một món của quán (GET /stores/:id/menu): bấm sticker mở Trang 6. */
@Immutable
data class StoreDish(val foodId: Long, val name: String)

/**
 * Dữ liệu Trang 9. [openHours] đã định dạng sẵn ("6h – 22h"). [imageUrl] null = quán chưa có ảnh, khung tem dùng tranh
 * mặc định. [isFavorite] = tim ở header (API /users/me/favorites/stores). [isCollected] = nút ruy băng "sưu tầm thẻ"
 * (CHƯA CÓ API, chỉ đổi icon tại chỗ).
 */
@Immutable
data class StoreCardUiState(
    val id: Long,
    val name: String,
    val address: String,
    val openHours: String,
    val isOpen: Boolean,
    val rating: Float,
    val ratingCount: Int,
    val imageUrl: String?,
    val dishes: List<StoreDish>,
    val isFavorite: Boolean = false,
    val isCollected: Boolean = false,
)

/**
 * Trang 9 — Thẻ quán (mockup bump-trang-9.png, chuẩn theo spec 1.11). Bố cục theo bề ngang W (số đo ở khung-con-thieu.md):
 * nền xanh rêu; header tên quán (tự co tới 18sp) + tim; khung tem vàng nghệ rộng 0,87W nghiêng -2°, ảnh quán cao 0,62W (tối đa
 * 34% chiều cao) với logo S ở góc + hàng sao; thẻ kem 0,87W có ô QR 0,22W, địa chỉ, giờ mở cửa; 3 sticker món 0,22W;
 * hàng nút "Chỉ đường" + ruy băng dính đáy. Mockup KHÔNG có thanh điều hướng 5 icon: làm theo mockup.
 * Nút tròn con dấu check-in (spec 1.11, bump-checkin.png) chưa thêm: chờ API check-in.
 */
@Composable
fun StoreCardScreen(
    state: StoreCardUiState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDirections: () -> Unit,
    onToggleCollect: () -> Unit,
    onDish: (StoreDish) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    val d = BumpTheme.dimens
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        val blockW = w * 0.87f
        val photoH = max(w * 0.42f, min(w * 0.62f, maxHeight * 0.34f))
        val sticker = (w * 0.22f).coerceIn(64.dp, 104.dp)
        val qr = (w * 0.22f).coerceIn(72.dp, 104.dp)
        Scaffold(
            containerColor = c.moss,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = state.name,
                    start = HeaderAction(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back), onBack),
                    end = listOf(
                        HeaderAction(
                            if (state.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            stringResource(if (state.isFavorite) R.string.cd_unfavorite_store else R.string.cd_favorite_store),
                            onToggleFavorite,
                        ),
                    ),
                )
            },
            bottomBar = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(c.moss)
                        .navigationBarsPadding()
                        .padding(horizontal = side, vertical = d.blockGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(d.blockGap),
                ) {
                    BumpButton(stringResource(R.string.store_directions), onDirections, Modifier.weight(1f))
                    BumpIconButton(
                        bookmarkIcon(state.isCollected),
                        stringResource(if (state.isCollected) R.string.cd_uncollect_store else R.string.cd_collect_store),
                        onToggleCollect,
                    )
                }
            },
        ) { innerPadding ->
            BoxWithConstraints(
                Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .paperGrain(c.ink, alpha = 0.06f, seed = 411),
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .padding(vertical = d.blockGap),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // mockup nghiêng ~2° ngược chiều kim đồng hồ (spec 1.5 ghi 1°; theo mockup)
                    StampFrame(c.turmeric, Modifier.width(blockW), tilt = -2f) {
                        StampContent(state, photoH, w)
                    }
                    InfoCard(state, qr, Modifier.padding(top = d.blockGap).width(blockW))
                    if (state.dishes.isNotEmpty()) {
                        Row(
                            Modifier.padding(top = d.blockGap).width(blockW),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            state.dishes.take(3).forEach { dish ->
                                FoodSticker(
                                    contentDescription = dish.name,
                                    size = sticker,
                                    modifier = Modifier.clickable(role = Role.Button) { onDish(dish) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Bên trong khung tem: nền kem, ảnh quán (cắt giữa) + logo S góc trên trái, hàng sao dưới ảnh. */
@Composable
private fun StampContent(state: StoreCardUiState, photoH: Dp, w: Dp) {
    val c = BumpTheme.colors
    val stars = if (state.ratingCount > 0) state.rating.roundToInt().coerceIn(0, 5) else 0
    val ratingDescription = if (state.ratingCount > 0) {
        stringResource(R.string.cd_store_rating, stringResource(R.string.rating_value, state.rating))
    } else {
        stringResource(R.string.store_no_rating)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.paper)
            .padding(w * 0.025f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(photoH).clip(RoundedCornerShape(2.dp))) {
            val photo = stringResource(R.string.cd_store_photo, state.name)
            if (state.imageUrl != null) {
                RemoteImage(state.imageUrl, photo, Modifier.fillMaxSize())
            } else {
                // quán chưa có ảnh: tranh mặc định (spec 1.5 StampFrame)
                Box(Modifier.fillMaxSize().background(c.indigo).padding(16.dp).semantics { contentDescription = photo }) {
                    StallPicture(Modifier.fillMaxSize())
                }
            }
            LogoBadge(Modifier.padding(w * 0.025f).size((w * 0.13f).coerceIn(40.dp, 60.dp)))
        }
        Row(
            Modifier
                .padding(top = w * 0.02f)
                .heightIn(min = 28.dp)
                .semantics(mergeDescendants = true) { contentDescription = ratingDescription },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(stars) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = c.turmeric, modifier = Modifier.size((w * 0.075f).coerceIn(24.dp, 36.dp)))
            }
        }
    }
}

/**
 * TODO(asset): logo chữ S (bump-logo.png) ở góc thẻ tem (spec 1.9). Tạm: ô vuông bo góc xanh rêu, chữ S vàng nghệ.
 */
@Composable
private fun LogoBadge(modifier: Modifier) {
    val c = BumpTheme.colors
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.moss)
            .handBorder(c.turmeric, RoundedCornerShape(8.dp), seed = 421, width = 1.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "S",
            style = BumpTheme.typography.title.copy(fontSize = (maxWidth.value * 0.6f).sp),
            color = c.turmeric,
            textAlign = TextAlign.Center,
        )
    }
}

/** Thẻ kem viền mực: ô QR bên trái; ghim đỏ + địa chỉ, đồng hồ vàng + giờ mở cửa bên phải. */
@Composable
private fun InfoCard(state: StoreCardUiState, qrSize: Dp, modifier: Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Row(
        modifier
            .clip(shape)
            .background(c.paper)
            .handBorder(c.ink, shape, seed = 431)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QrPlaceholder(Modifier.size(qrSize))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoLine(Icons.Filled.LocationOn, c.brick, state.address)
            InfoLine(BumpIcons.Clock, c.turmeric, state.openHours)
            if (!state.isOpen) {
                Text(stringResource(R.string.stores_closed), style = BumpTheme.typography.label, color = c.brick)
            }
        }
    }
}

@Composable
private fun InfoLine(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, text: String) {
    val c = BumpTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            text,
            style = BumpTheme.typography.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = c.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/**
 * TODO(qr): ô QR GIỮ CHỖ, cố ý KHÔNG vẽ mã giả (khách quét mã giả sẽ tưởng app lỗi). Chỉ vẽ 3 ô định vị ở góc + khung
 * nét đứt. Mã thật cần thư viện tạo QR (chờ duyệt) và nhóm chốt nội dung mã (link mở Thẻ quán, cho màn Quét mã Trang 17).
 */
@Composable
private fun QrPlaceholder(modifier: Modifier) {
    val c = BumpTheme.colors
    val description = stringResource(R.string.cd_store_qr_placeholder)
    Canvas(modifier.semantics { contentDescription = description }) {
        val m = size.width / 21f // QR phiên bản 1: 21 ô
        fun finder(x: Float, y: Float) {
            drawRect(c.ink, Offset(x, y), Size(m * 7, m * 7))
            drawRect(c.paper, Offset(x + m, y + m), Size(m * 5, m * 5))
            drawRect(c.ink, Offset(x + m * 2, y + m * 2), Size(m * 3, m * 3))
        }
        finder(0f, 0f)
        finder(size.width - m * 7, 0f)
        finder(0f, size.height - m * 7)
        drawRect(
            c.ink.copy(alpha = 0.4f),
            Offset(m * 8, m * 8),
            Size(size.width - m * 9, size.height - m * 9),
            style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))),
        )
    }
}

/** Ruy băng đánh dấu (TODO(asset): icon vẽ tay): rỗng = chưa sưu tầm, đặc = đã sưu tầm. */
private fun bookmarkIcon(filled: Boolean): ImageVector = if (filled) BookmarkFilled else BookmarkOutline

private val BookmarkOutline: ImageVector by lazy { bookmark(filled = false) }
private val BookmarkFilled: ImageVector by lazy { bookmark(filled = true) }

private fun bookmark(filled: Boolean): ImageVector =
    ImageVector.Builder(if (filled) "BookmarkFilled" else "BookmarkOutline", 24.dp, 24.dp, 24f, 24f).apply {
        val black = SolidColor(androidx.compose.ui.graphics.Color.Black)
        path(
            fill = if (filled) black else null,
            stroke = black,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(6.5f, 3.5f); horizontalLineTo(17.5f); verticalLineTo(20.5f)
            lineTo(12f, 16.5f); lineTo(6.5f, 20.5f); close()
        }
    }.build()

// ---------- dữ liệu giả cho @Preview và màn debug ----------

internal val PreviewStoreCard = StoreCardUiState(
    id = 1,
    name = "Bún bò mụ Rơi",
    address = "18 Nguyễn Huệ",
    openHours = "6h – 22h",
    isOpen = true,
    rating = 4.2f,
    ratingCount = 120,
    imageUrl = null,
    dishes = listOf(StoreDish(1, "Bún bò Huế"), StoreDish(2, "Bánh bèo"), StoreDish(3, "Bánh xèo")),
)

/** Tên dài, địa chỉ dài, đóng cửa, chưa có đánh giá, chỉ 1 món. */
internal val PreviewStoreCardLong = PreviewStoreCard.copy(
    name = "Bánh xèo bà Dưỡng Hoàng Diệu",
    address = "K280/23 Hoàng Diệu, Hải Châu, Đà Nẵng",
    isOpen = false,
    ratingCount = 0,
    dishes = listOf(StoreDish(3, "Bánh xèo")),
    isFavorite = true,
    isCollected = true,
)

@Composable
private fun StoreCardPreview(state: StoreCardUiState = PreviewStoreCard) {
    BumpTheme {
        StoreCardScreen(state, onBack = {}, onToggleFavorite = {}, onDirections = {}, onToggleCollect = {}, onDish = {})
    }
}

// Bộ máy kiểm tra bắt buộc (spec 1.14). Preview không có thanh trạng thái thật nên header thấp hơn trên máy thật.

@Preview(name = "1 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun StoreCardPreviewSmall() = StoreCardPreview()

@Preview(name = "2 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun StoreCardPreviewCommon() = StoreCardPreview()

@Preview(name = "2b · Tên dài, đóng cửa, chưa đánh giá · 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun StoreCardPreviewLong() = StoreCardPreview(PreviewStoreCardLong)

@Preview(name = "3 · Lớn 412×915", widthDp = 412, heightDp = 915)
@Composable
private fun StoreCardPreviewLarge() = StoreCardPreview()

@Preview(name = "4 · Rất rộng 480×1000", widthDp = 480, heightDp = 1000)
@Composable
private fun StoreCardPreviewWide() = StoreCardPreview()

@Preview(name = "5 · Cỡ chữ 1,3 · 393×852", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun StoreCardPreviewFontScale() = StoreCardPreview()

@Preview(name = "6a · Tiếng Nhật 393×852", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun StoreCardPreviewJa() = StoreCardPreview()

@Preview(name = "6b · Tiếng Anh 393×852", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun StoreCardPreviewEn() = StoreCardPreview()
