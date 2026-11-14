package com.pbl4.food.v2.ui.checkin

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.NearbyStoreHit
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpDialog
import com.pbl4.food.v2.ui.components.BumpOutlineButton
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.StallPicture
import com.pbl4.food.v2.ui.components.dialogBody
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.theme.BumpFonts
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Khoảnh khắc check-in (mockup `bump-checkin.png` khung 2, spec 1.12): nền bản đồ tối (tạm: nền graffiti phủ chàm, chờ
 * Vietmap), vòng sơn vàng nắng + xanh rêu `splatter_soft` bung ra (người dùng duyệt 14/11 23:20, thay `splatter` đỏ), huy hiệu SAN `badge_bump` rơi xuống giữa màn: phóng 1,4 → 1, xoay −8° trong
 * 250 ms; dải giấy `paper_label` ghi tên quán. Tự đóng sau ≈1,8 s hoặc chạm để bỏ qua -> [onDone].
 * Chỉ hiện khi check-in LẦN ĐẦU (`first_time: true`). Bước 3 (huy hiệu bay về ghim, vệt mới) chờ bản đồ Vietmap.
 */
@Composable
fun CheckinMoment(storeName: String, onDone: () -> Unit, modifier: Modifier = Modifier, autoCloseMs: Long = 1_800) {
    val c = BumpTheme.colors
    val scale = remember { Animatable(1.4f) }
    val rotation = remember { Animatable(0f) }
    val splash = remember { Animatable(0f) }
    val label = remember { Animatable(0f) }
    BackHandler(onBack = onDone)
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(250, easing = FastOutSlowInEasing)) }
        launch { rotation.animateTo(-8f, tween(250, easing = FastOutSlowInEasing)) }
        launch { delay(150); splash.animateTo(1f, tween(250)) }
        launch { delay(300); label.animateTo(1f, tween(250)) }
        if (autoCloseMs > 0) { delay(autoCloseMs); onDone() }
    }
    val description = stringResource(R.string.checkin_done, storeName)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(c.indigo)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
            .semantics { contentDescription = description; liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        val w = maxWidth
        // TODO(map): bản đồ Vietmap tối. Tạm: ảnh nền graffiti phủ chàm 70% (quy tắc 0A: không vẽ đường phố bằng code)
        Image(painterResource(R.drawable.bg_graffiti), null, Modifier.fillMaxSize().alpha(0.3f), contentScale = ContentScale.Crop)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painterResource(R.drawable.splatter_soft), null,
                    Modifier.size(w * 0.95f).scale(0.7f + 0.3f * splash.value).alpha(splash.value),
                )
                Image(
                    painterResource(R.drawable.badge_bump), null,
                    Modifier.size(w * 0.62f).scale(scale.value).rotate(rotation.value),
                )
            }
            Box(
                // ảnh paper_label đã nghiêng sẵn ≈ −10°; xoay +5° -> tổng ≈ −5° như mockup khung 2 (đo 14/11: −4,8°)
                Modifier.offset(y = -(w * 0.22f)).width(w * 0.7f).alpha(label.value).rotate(5f),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.paper_label), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                Text(
                    storeName,
                    style = BumpTheme.typography.body.copy(fontFamily = BumpFonts.Hand, fontSize = BumpScale.sp(0.075f, 22f, 30f)),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = w * 0.08f),
                )
            }
        }
    }
}

/**
 * Hộp "Có phải quán X?" (spec 1.18: quét món tại quán -> quán gần nhất trong 100 m có bán món đó). 1 quán: tên + khoảng
 * cách, nút "Đúng, check-in" và "Không phải". Nhiều quán: mỗi quán 1 nút để chọn, cuối cùng "Không phải".
 */
@Composable
fun StoreAskDialog(stores: List<NearbyStoreHit>, onPick: (NearbyStoreHit) -> Unit, onDismiss: () -> Unit) {
    val c = BumpTheme.colors
    val w = BumpScale.w().dp
    val one = stores.size == 1
    BumpDialog(
        title = stringResource(if (one) R.string.checkin_ask_one else R.string.checkin_ask_many),
        onDismiss = onDismiss,
        illustration = { StallPicture(Modifier.size(w * 0.3f), 0) },
        buttons = {
            if (one) {
                BumpButton(stringResource(R.string.checkin_yes), { onPick(stores[0]) }, Modifier.fillMaxWidth())
            } else {
                stores.take(3).forEach { s -> BumpOutlineButton(s.name, { onPick(s) }, Modifier.fillMaxWidth()) }
            }
            BumpOutlineButton(stringResource(R.string.checkin_no), onDismiss, Modifier.fillMaxWidth())
        },
    ) {
        if (one) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stores[0].name, style = scaled(BumpScale.row(), FontWeight.Bold), color = c.ink, textAlign = TextAlign.Center)
                Text(stringResource(R.string.checkin_distance, stores[0].distanceM), style = dialogBody(), color = c.ink)
            }
        }
    }
}

@Preview(name = "Khoảnh khắc check-in 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun CheckinMomentPreview() = BumpTheme { CheckinMoment("Bún bò mụ Rơi", {}, autoCloseMs = 0) }
