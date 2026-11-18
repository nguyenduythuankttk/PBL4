package com.pbl4.food.v2.ui.checkin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpOutlineButton
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.theme.BumpTheme
import java.text.NumberFormat

/** "35 m" / "1,2 km" (dấu thập phân theo ngôn ngữ đang dùng). */
@Composable
fun formatDistance(meters: Int): String {
    if (meters < 1000) return stringResource(R.string.distance_m, meters)
    val nf = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 1; minimumFractionDigits = 1 }
    return stringResource(R.string.distance_km, nf.format(meters / 1000.0))
}

/** Chữ tiêu đề lớn của 2 màn check-in (mockup bump-man-moi-2: "Bạn đang ở xa quán" rộng ≈ 0,82W). */
@Composable
private fun bigTitle() = scaled(BumpScale.sp(0.1f, 30f, 40f), FontWeight.Bold)

/** Thân màn giấy kem: hình, tiêu đề, câu, 2 nút; nút dưới cùng, nội dung giữa (mockup bump-man-moi-2 màn 1 và 3). */
@Composable
private fun PaperPrompt(
    picture: @Composable (Dp) -> Unit,
    title: String,
    body: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize().paperGrain(c.ink, alpha = 0.06f, seed = 521)) {
        val w = maxWidth
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .navigationBarsPadding()
                .padding(horizontal = w * 0.06f, vertical = w * 0.05f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // ô hình lấy phần cao còn lại; hình dùng widthIn + aspectRatio nên tự thu nhỏ khi ô thấp hơn hình
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { picture(w) }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(w * 0.03f)) {
                Text(title, style = bigTitle(), color = c.ink, textAlign = TextAlign.Center)
                Text(body, style = scaled(BumpScale.field(), FontWeight.Normal), color = c.ink, textAlign = TextAlign.Center)
            }
            Column(
                Modifier.padding(top = w * 0.08f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(w * 0.035f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // mockup vẽ chữ nút nét thường; giữ chữ đậm như mọi nút khác của app (đồng bộ BumpButton)
                BumpButton(primary, onPrimary, Modifier.fillMaxWidth())
                BumpOutlineButton(secondary, onSecondary, Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * "Bạn đang ở xa quán" (mockup bump-man-moi-2 màn 1): check-in QR bị server từ chối `too far from store`.
 * Hình `illus_too_far` (lượt F) + chữ khoảng cách do code viết ([distanceM] null = không biết vị trí -> không hiện số).
 */
@Composable
fun TooFarScreen(distanceM: Int?, onBack: () -> Unit, onDirections: () -> Unit, onLater: () -> Unit) {
    val c = BumpTheme.colors
    Scaffold(
        containerColor = c.paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { BumpHeader(title = stringResource(R.string.checkin_title), start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack)) },
    ) { inner ->
        val distance = distanceM?.let { formatDistance(it) }
        PaperPrompt(
            picture = { w ->
                val pic = painterResource(R.drawable.illus_too_far)
                // widthIn (không phải width): máy thấp 360x640dp thì hình thu nhỏ vừa ô, không tràn đè header / tiêu đề
                BoxWithConstraints(Modifier.widthIn(max = w * 0.8f).aspectRatio(pic.intrinsicSize.width / pic.intrinsicSize.height)) {
                    Image(pic, contentDescription = null, modifier = Modifier.fillMaxSize())
                    // chữ khoảng cách đặt vào khoảng trống phía trên đường chấm, giữa người và ghim (theo bề ngang hình thật)
                    distance?.let {
                        Text(
                            it, style = scaled(BumpScale.field(), FontWeight.SemiBold), color = c.ink,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = maxWidth * 0.15f, top = maxWidth * 0.25f),
                        )
                    }
                }
            },
            title = stringResource(R.string.too_far_title),
            body = stringResource(R.string.too_far_body),
            primary = stringResource(R.string.store_directions),
            onPrimary = onDirections,
            secondary = stringResource(R.string.too_far_later),
            onSecondary = onLater,
            modifier = Modifier.padding(inner),
        )
    }
}

/**
 * "Cho SAN biết bạn đang ở đâu?" (mockup bump-man-moi-2 màn 3): giải thích trước khi xin quyền vị trí hệ thống.
 * Chỉ dùng ở bản API thật (server kiểm khoảng cách ≤ 100 m); bản giả không cần vị trí.
 */
@Composable
fun LocationAskScreen(onAllow: () -> Unit, onLater: () -> Unit) {
    val c = BumpTheme.colors
    Box(Modifier.fillMaxSize().background(c.paper).statusBarsPadding()) {
        PaperPrompt(
            picture = { w ->
                val pic = painterResource(R.drawable.illus_location_map)
                Image(pic, contentDescription = null, modifier = Modifier.widthIn(max = w * 0.78f).aspectRatio(pic.intrinsicSize.width / pic.intrinsicSize.height))
            },
            title = stringResource(R.string.location_title),
            body = stringResource(R.string.location_body),
            primary = stringResource(R.string.location_allow),
            onPrimary = onAllow,
            secondary = stringResource(R.string.location_later),
            onSecondary = onLater,
        )
    }
}

/** Dấu "ĐÃ ĐẾN" góc khung tem Trang 9 (mockup bump-man-moi-2 màn 2): con dấu `seal_blank` + chữ đỏ gạch, nghiêng. */
@Composable
fun VisitedSeal(size: Dp, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    Box(modifier.size(size).rotate(-14f), contentAlignment = Alignment.Center) {
        // lòng dấu trong suốt (thấy ảnh quán) -> lót tròn kem để chữ đọc được, như mockup
        Box(Modifier.size(size * 0.7f).background(c.paper.copy(alpha = 0.92f), CircleShape))
        Image(painterResource(R.drawable.seal_blank), contentDescription = null, modifier = Modifier.fillMaxSize())
        Text(stringResource(R.string.checkin_visited), style = scaled(BumpScale.sp(0.048f, 15f, 22f), FontWeight.Bold), color = c.brick, maxLines = 1)
    }
}

/** Thanh thông báo tối ở đáy màn (mockup Trang 9 "Bạn đã check-in quán này từ trước"). */
@Composable
fun CheckinNotice(text: String, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val w = BumpScale.w().dp
    Text(
        text,
        style = scaled(BumpScale.sp(0.058f, 18f, 24f), FontWeight.Normal), // mockup 1 dòng
        color = c.paper,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .background(c.ink.copy(alpha = 0.92f), RoundedCornerShape(14.dp))
            .padding(horizontal = w * 0.04f, vertical = w * 0.03f),
    )
}

@Preview(name = "Quá xa quán 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun TooFarPreview() = BumpTheme { TooFarScreen(1200, {}, {}, {}) }

@Preview(name = "Xin quyền vị trí 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun LocationAskPreview() = BumpTheme { LocationAskScreen({}, {}) }
