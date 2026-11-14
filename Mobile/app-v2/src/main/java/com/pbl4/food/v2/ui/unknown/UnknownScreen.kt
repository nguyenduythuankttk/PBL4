package com.pbl4.food.v2.ui.unknown

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIconButton
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.ConfidenceBar
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.components.percentOf
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Dữ liệu Trang 7 — Chưa rõ món: scan có recognized = false (docs/api-thay-doi-11-2026.txt).
 * [confidence]: độ tin cậy của món đứng đầu; [threshold]: trường `threshold` API trả về (không ghi cứng 0,6).
 * Luồng stream chỉ gửi kết quả khi đã chốt, nên màn này chỉ có dữ liệu từ luồng chụp 1 ảnh (PROMPT mục 8, vấn đề 2).
 */
@Immutable
data class UnknownUiState(
    val confidence: Float,
    val threshold: Float,
)

/**
 * Trang 7 — Chưa rõ món (mockup bump-dot-B.png, khung trái). Bố cục theo bề ngang W (spec 1.14, số đo ở
 * khung-con-thieu.md): nền chàm; tranh minh họa cao 0,78W (tối đa 36% chiều cao); thanh độ tin cậy rộng 88% W;
 * 3 thẻ mẹo vuông 0,27W (tối đa 108dp) có nhãn dưới; hàng nút "Quét lại" + bút chì (sửa món sai) dính đáy.
 * Mockup KHÔNG có thanh điều hướng 5 icon ở màn này: làm theo mockup.
 */
@Composable
fun UnknownScreen(
    state: UnknownUiState,
    onBack: () -> Unit,
    onNotifications: () -> Unit,
    onRescan: () -> Unit,
    onFixDish: () -> Unit,
    modifier: Modifier = Modifier,
    hasNewNotification: Boolean = false,
) {
    val c = BumpTheme.colors
    val d = BumpTheme.dimens
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        // tranh rộng 0,55W, tỉ lệ cao/rộng 1,23 → cần cao 0,68W + 12% đệm trên cho dấu "?" ≈ 0,78W (SUA-LAN-2 5B)
        val illustrationH = max(w * 0.45f, min(w * 0.78f, maxHeight * 0.36f))
        val tile = min(w * 0.27f, 108.dp) // SUA-LAN-2 5B: ô vuông 0,27W, icon 0,22W
        Scaffold(
            containerColor = c.indigo,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.unknown_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                    end = listOf(
                        HeaderAction(BumpIcons.Bell, stringResource(R.string.cd_nav_notifications), onNotifications, badge = hasNewNotification),
                    ),
                )
            },
            bottomBar = {
                // Hàng nút dính đáy, chừa vùng điều hướng hệ thống
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(c.indigo)
                        .navigationBarsPadding()
                        .padding(horizontal = side, vertical = d.blockGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(d.blockGap),
                ) {
                    BumpButton(stringResource(R.string.unknown_rescan), onRescan, Modifier.weight(1f))
                    // Bút chì: chọn đúng món (POST /scans/:id/confirm), hộp chọn món chờ mockup (spec 1.13)
                    BumpIconButton(BumpIcons.Pencil, stringResource(R.string.cd_fix_dish), onFixDish, fill = c.turmeric)
                }
            },
        ) { innerPadding ->
            BoxWithConstraints(
                Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .paperGrain(c.paper, alpha = 0.06f, seed = 191),
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .padding(horizontal = side, vertical = d.blockGap),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PlaceholderIllustration(illustrationH, stringResource(R.string.cd_unknown_illustration))
                    ConfidenceBar(
                        value = state.confidence,
                        threshold = state.threshold,
                        contentDescription = stringResource(
                            R.string.cd_confidence_bar, percentOf(state.confidence), percentOf(state.threshold),
                        ),
                        modifier = Modifier.padding(horizontal = w * 0.01f, vertical = d.blockGap / 2),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TipTile(BumpIcons.HandPhone, stringResource(R.string.unknown_tip_closer), tile, seed = 201)
                        TipTile(BumpIcons.Bulb, stringResource(R.string.unknown_tip_light), tile, seed = 202)
                        TipTile(BumpIcons.Viewfinder, stringResource(R.string.unknown_tip_whole_plate), tile, seed = 203)
                    }
                }
            }
        }
    }
}

/** Thẻ mẹo: ô vuông vàng nghệ viền kem, hình minh họa, nhãn ≤ 2 từ chữ kem đậm bên dưới. Không bấm. */
@Composable
private fun TipTile(icon: Int, label: String, size: Dp, seed: Int) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .background(c.turmeric, shape)
                .paperGrain(c.ink, seed = seed)
                .handBorder(c.paper, shape, seed = seed, width = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            // icon vẽ tay lòng kem (SUA-LAN-2 5B). TODO(asset): plate_empty trong khung ngắm (Gemini lượt C)
            ColorIcon(icon, size * (0.22f / 0.27f), fill = c.paper)
        }
        Text(
            label,
            style = BumpTheme.typography.heading,
            color = c.paper,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 6.dp).width(size * 1.1f), // 3 × 1,1 × 0,27W = 0,89W, vừa lòng 0,9W
        )
    }
}

/** Tranh "người gãi đầu cầm đĩa trống" (asset-illus.png -> illus_confused) + 3 dấu hỏi vàng tươi như mockup (chữ). */
@Composable
private fun PlaceholderIllustration(height: Dp, description: String) {
    val c = BumpTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height, max = height)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.illus_confused), contentDescription = null, modifier = Modifier.width(com.pbl4.food.v2.ui.components.BumpScale.w().dp * 0.55f).padding(top = height * 0.12f))
        // TODO(asset): question_marks (Gemini lượt D); tạm chữ Patrick Hand vàng nghệ 0,16W
        val q = com.pbl4.food.v2.ui.components.BumpScale.w().sp * 0.16f
        val style = androidx.compose.ui.text.TextStyle(fontFamily = com.pbl4.food.v2.ui.theme.BumpFonts.Hand, fontSize = q, lineHeight = q)
        Text("?", style = style, color = c.turmeric, modifier = Modifier.align(Alignment.TopStart).padding(start = height * 0.2f, top = height * 0.1f))
        Text("?", style = style, color = c.turmeric, modifier = Modifier.align(Alignment.TopCenter))
        Text("?", style = style, color = c.turmeric, modifier = Modifier.align(Alignment.TopEnd).padding(end = height * 0.2f, top = height * 0.1f))
    }
}

// ---------- dữ liệu giả cho @Preview ----------

internal val PreviewUnknown = UnknownUiState(confidence = 0.42f, threshold = 0.6f)

@Composable
private fun UnknownPreview(state: UnknownUiState = PreviewUnknown) {
    BumpTheme {
        UnknownScreen(state, onBack = {}, onNotifications = {}, onRescan = {}, onFixDish = {}, hasNewNotification = true)
    }
}

// Bộ máy kiểm tra bắt buộc (spec 1.14). Preview không có thanh trạng thái thật nên header chỉ cao 64dp.

@Preview(name = "1 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun UnknownPreviewSmall() = UnknownPreview()

@Preview(name = "2 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun UnknownPreviewCommon() = UnknownPreview()

@Preview(name = "3 · Lớn 412×915", widthDp = 412, heightDp = 915)
@Composable
private fun UnknownPreviewLarge() = UnknownPreview()

@Preview(name = "4 · Rất rộng 480×1000", widthDp = 480, heightDp = 1000)
@Composable
private fun UnknownPreviewWide() = UnknownPreview()

@Preview(name = "5 · Cỡ chữ 1,3 · 393×852", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun UnknownPreviewFontScale() = UnknownPreview()

@Preview(name = "6a · Tiếng Nhật 393×852", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun UnknownPreviewJa() = UnknownPreview()

@Preview(name = "6b · Tiếng Anh 393×852, 57% sát ngưỡng 60%", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun UnknownPreviewEnNear() = UnknownPreview(PreviewUnknown.copy(confidence = 0.57f))
