package com.pbl4.food.v2.ui.components

import androidx.compose.ui.res.painterResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/** Quán hiện trên "Thẻ quán" của tấm kéo lên (dữ liệu từ API /stores, chưa nối). */
@Immutable
data class StoreCardInfo(val name: String, val address: String, val rating: Float)

/**
 * HomeSheet (spec 1.5, mockup bump-home.png):
 * - Thu gọn: 2 nút vuông ở góc dưới trái (xe đẩy nền đỏ gạch, thẻ quán nền vàng nghệ) + tay nắm kem 40×4dp
 *   (mockup thiếu tay nắm, spec 1.11 yêu cầu có).
 * - Kéo lên: tấm chàm bo góc trên, nằm TRÊN thanh điều hướng (thanh luôn hiện, spec 1.11), chứa thẻ "Xe đẩy"
 *   và "Thẻ quán". Kéo tay nắm lên/xuống hoặc bấm tay nắm để đổi trạng thái.
 * Chức năng nút "Xe đẩy" nhóm chưa chốt (PROMPT mục 8, vấn đề 7): có nút, chưa có hành động.
 */
@Composable
fun HomeSheet(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    store: StoreCardInfo?,
    onCart: () -> Unit,
    onStore: () -> Unit,
    squareSize: Dp,
    cardHeight: Dp,
    sidePadding: Dp,
    modifier: Modifier = Modifier,
    onCamera: (() -> Unit)? = null,
    /** Sát mép phải hàng nút vuông lúc thu gọn, căn đáy theo hàng (Trang chủ: nút vị trí + cần gạt lọc quán) */
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = BumpTheme.colors
    Column(modifier.fillMaxWidth()) {
        if (!expanded) {
            // Thu gọn: 2 nút vuông góc dưới trái
            Row(
                Modifier.fillMaxWidth().padding(start = sidePadding, end = sidePadding, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(sidePadding * 0.6f),
                verticalAlignment = Alignment.Bottom,
            ) {
                SquareButton(c.brick, R.drawable.illus_cart, stringResource(R.string.home_cart), onCart, squareSize, seed = 211, picture = true)
                SquareButton(c.turmeric, R.drawable.illus_qr_card, stringResource(R.string.home_store_card), onStore, squareSize, seed = 212, picture = true)
                // nút thứ 3 (người dùng chốt 13/11): mở Trang 4 Nhận diện, vì tab la bàn đã chuyển sang Ba miền
                if (onCamera != null) SquareButton(c.moss, BumpIcons.Camera, stringResource(R.string.home_camera), onCamera, squareSize, seed = 213)
                if (trailing != null) {
                    Spacer(Modifier.weight(1f))
                    trailing()
                }
            }
        }
        // Tấm chàm: lúc thu gọn chỉ còn dải mỏng chứa tay nắm; kéo lên thì mở thêm 2 thẻ
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.shadow(12.dp, shape, ambientColor = c.ink, spotColor = c.ink) else Modifier)
                .clip(shape)
                .background(if (expanded) c.indigo else c.indigo.copy(alpha = 0f))
                // mép trên tấm: nét kem mờ để tách khỏi bản đồ cùng màu chàm (mockup có viền sáng nhẹ)
                .drawWithContent {
                    drawContent()
                    if (expanded) {
                        val r = 20.dp.toPx()
                        val s = 1.5.dp.toPx()
                        val edge = Path().apply {
                            moveTo(s / 2, size.height)
                            lineTo(s / 2, r)
                            arcTo(Rect(s / 2, s / 2, r * 2, r * 2), 180f, 90f, false)
                            lineTo(size.width - r, s / 2)
                            arcTo(Rect(size.width - r * 2, s / 2, size.width - s / 2, r * 2), 270f, 90f, false)
                            lineTo(size.width - s / 2, size.height)
                        }
                        drawPath(edge, c.paper.copy(alpha = 0.25f), style = Stroke(width = s))
                    }
                }
                .pointerInput(expanded) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -24.dp.toPx()) onExpandedChange(true)
                            if (total > 24.dp.toPx()) onExpandedChange(false)
                        },
                    ) { _, dy -> total += dy }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Handle(expanded) { onExpandedChange(!expanded) }
            AnimatedVisibility(expanded, enter = expandVertically(), exit = shrinkVertically()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = sidePadding, end = sidePadding, bottom = sidePadding),
                    horizontalArrangement = Arrangement.spacedBy(sidePadding),
                ) {
                    CartCard(onCart, Modifier.weight(1f).height(cardHeight))
                    StoreCard(store, onStore, Modifier.weight(1f).height(cardHeight))
                }
            }
        }
    }
}

/** Tay nắm kem 40×4dp, vùng chạm 48dp. */
@Composable
private fun Handle(expanded: Boolean, onClick: () -> Unit) {
    val c = BumpTheme.colors
    val description = stringResource(if (expanded) R.string.cd_sheet_collapse else R.string.cd_sheet_expand)
    Box(
        Modifier
            .size(width = 96.dp, height = 28.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 40.dp, height = 4.dp).background(c.paper, RoundedCornerShape(2.dp)))
    }
}

/** Nút vuông lúc thu gọn: tranh xe đẩy / tem Thẻ quán (asset-illus.png), máy ảnh = icon vẽ tay. */
@Composable
private fun SquareButton(
    color: androidx.compose.ui.graphics.Color,
    icon: Int,
    description: String,
    onClick: () -> Unit,
    size: Dp,
    seed: Int,
    /** true: [icon] là tranh nhiều màu (illus_*), không tô màu */
    picture: Boolean = false,
) {
    val c = BumpTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .size(size)
            .shadow(6.dp, shape, ambientColor = c.ink, spotColor = c.ink)
            .clip(shape)
            .background(color)
            .paperGrain(c.ink, seed = seed)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(c.ink, shape, seed = seed)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (picture) androidx.compose.foundation.Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(size * 0.8f))
        else Icon(painterResource(icon), contentDescription = null, tint = c.contentOn(color), modifier = Modifier.size(size * 0.5f))
    }
}

/** Thẻ "Xe đẩy": nền đỏ gạch, chữ kem in hoa, tranh xe đẩy (illus_cart). */
@Composable
private fun CartCard(onClick: () -> Unit, modifier: Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Column(
        modifier
            .clip(shape)
            .background(c.brick)
            .paperGrain(c.ink, seed = 221)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.home_cart).uppercase(), style = BumpTheme.typography.title, color = c.paper, maxLines = 1)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(painterResource(R.drawable.illus_cart), contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}

/** "Thẻ quán": nền vàng nghệ, tiêu đề đen mực, hộp kem chứa tên quán in hoa, địa chỉ, điểm ★; sticker món dưới. */
@Composable
private fun StoreCard(store: StoreCardInfo?, onClick: () -> Unit, modifier: Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Column(
        modifier
            .clip(shape)
            .background(c.turmeric)
            .paperGrain(c.ink, seed = 231)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            stringResource(R.string.home_store_card),
            style = BumpTheme.typography.heading,
            color = c.ink,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (store != null) {
            Column(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .background(c.paper)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                // tên dài thì 2 dòng thay vì cắt (font hệ thống rộng hơn chữ hẹp của mockup)
                Text(store.name.uppercase(), style = BumpTheme.typography.heading.copy(fontSize = 16.sp, lineHeight = 20.sp), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(store.address, style = BumpTheme.typography.label, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(" " + stringResource(R.string.rating_value, store.rating), style = BumpTheme.typography.label, color = c.ink)
                    Icon(painterResource(BumpIcons.Star), contentDescription = null, tint = c.turmeric, modifier = Modifier.size(16.dp))
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            FoodSticker(contentDescription = "", size = 64.dp, food = "pho") // món nổi bật của quán (dữ liệu giả)
        }
    }
}
