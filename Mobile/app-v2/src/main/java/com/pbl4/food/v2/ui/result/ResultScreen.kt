package com.pbl4.food.v2.ui.result

import com.pbl4.food.v2.ui.i18n.translatedText
import com.pbl4.food.v2.ui.components.BumpIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.pbl4.food.v2.ui.common.RemoteImage
import com.pbl4.food.v2.ui.components.foodStickerRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIconButton
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.Candidate
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.PercentStamp
import com.pbl4.food.v2.ui.components.TopCandidates
import com.pbl4.food.v2.ui.components.VerifiedSeal
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.components.percentOf
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dữ liệu Trang 5, khớp GET /scans (docs/api-thay-doi-11-2026.txt): results[] đã xếp theo confidence giảm dần.
 * Màn này chỉ dùng khi scan có recognized = true; recognized = false là Trang 7.
 */
@Immutable
data class ResultUiState(
    val scanId: Long,
    /** Top-5 từ API, phần tử đầu là món được nhận diện */
    val results: List<Candidate>,
) {
    val best: Candidate get() = results.first()
    val others: List<Candidate> get() = results.drop(1).take(4)
}

/**
 * Trang 5 — Kết quả nhận diện (mockup bump-dot-A.png, khung giữa).
 * Màn không tự gọi API: ViewModel (giai đoạn sau) hoặc @Preview truyền [state] vào.
 *
 * Bố cục theo bề ngang màn W (spec 1.14, "Quy tắc bố cục cho MỌI điện thoại"):
 * - header = thanh trạng thái + 64dp, 3 khối 1 : 2 : 1 (topBar, đứng yên);
 * - khối tranh cao 0,75W, không quá 40% chiều cao màn, máy ngắn co tới 0,5W;
 * - tên món tự co 26–44sp cho vừa 1 dòng, tên dài thì 2 dòng;
 * - hộp top-4 rộng 90% W (lề 5% W mỗi bên, tối thiểu 16dp), cao theo nội dung; nút 52dp;
 * - thanh điều hướng 64dp + vùng điều hướng hệ thống (bottomBar, dính đáy).
 * Khoảng trống dư chia đều giữa các khối; máy ngắn thì phần giữa cuộn được.
 */
@Composable
fun ResultScreen(
    state: ResultUiState,
    onBack: () -> Unit,
    onDetails: () -> Unit,
    onShowStores: () -> Unit,
    onNotifications: () -> Unit,
    onSelectTab: (BumpTab) -> Unit,
    modifier: Modifier = Modifier,
    hasNewNotification: Boolean = false,
    /** Link phụ "Không phải món này?" dưới hàng nút (spec 1.19 Q5, mockup bump-man-g-1 màn trái); null = ẩn */
    onWrongDish: (() -> Unit)? = null,
    /** Ảnh đại diện món (GET /foods/:id, ảnh đầu): chỉ dùng khi app chưa có tranh sticker cho món (món admin mới thêm) */
    coverUrl: String? = null,
) {
    val c = BumpTheme.colors
    val d = BumpTheme.dimens
    val best = state.best
    val percent = percentOf(best.confidence)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        // có link "Không phải món này?" (48dp vùng bấm) thì khối tranh thấp đi đúng 48dp để cả màn vẫn vừa 360×800 không cuộn
        // (đo realme 15/11: dưới hàng nút chỉ còn ≈ 21dp). Các khối khác giữ số đo Trang 5 đã duyệt.
        val heroH = max(w * 0.5f, min(w * 0.75f, maxHeight * 0.4f) - (if (onWrongDish != null) 48.dp else 0.dp))
        val side = max(w * 0.05f, 16.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // header và thanh dưới tự xử lý vùng hệ thống
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.result_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                    end = listOf(
                        HeaderAction(
                            BumpIcons.Bell,
                            stringResource(R.string.cd_nav_notifications),
                            onNotifications,
                            badge = hasNewNotification,
                        ),
                    ),
                )
            },
            bottomBar = { BumpBottomNav(selected = BumpTab.Home, onSelect = onSelectTab) },
        ) { innerPadding ->
            BoxWithConstraints(
                Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .paperGrain(c.ink),
            ) {
                val viewportH = maxHeight
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Hero(best.name, best.lang, heroH, coverUrl)
                    // Phần kem cao tối thiểu bằng chỗ còn lại để chia đều khoảng trống; dài hơn thì cuộn
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = (viewportH - heroH).coerceAtLeast(0.dp))
                            .padding(horizontal = side, vertical = d.blockGap / 2),
                        // chia đều khoảng dư; mỗi khối tự chừa nửa khoảng cách 12dp trên/dưới để máy ngắn vẫn có khe
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val gap = Modifier.padding(vertical = d.blockGap / 2)
                        Row(gap, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d.blockGap)) {
                            FoodName(translatedText(best.name, best.lang), Modifier.weight(1f, fill = false))
                            PercentStamp(
                                text = stringResource(R.string.percent_value, percent),
                                contentDescription = stringResource(R.string.cd_confidence, percent),
                            )
                        }
                        if (state.others.isNotEmpty()) TopCandidates(state.others, gap)
                        Row(gap, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d.blockGap)) {
                            // mockup: nút "Chi tiết" 0,62W, nút ghim 0,23W -> tỉ lệ 2,7 : 1; ghim là chữ nhật bo góc (spec 1.14)
                            BumpButton(stringResource(R.string.result_details), onDetails, Modifier.weight(2.7f))
                            BumpIconButton(
                                BumpIcons.Pin,
                                stringResource(R.string.cd_show_stores),
                                onShowStores,
                                modifier = Modifier.weight(1f),
                                shape = BumpTheme.shapes.button,
                            )
                        }
                        if (onWrongDish != null) {
                            // đo 15/11: chữ hoa mockup 0,044W -> cỡ 0,061W, chữ thường gạch chân, căn giữa ngay dưới hàng nút
                            com.pbl4.food.v2.ui.components.BumpTextLink(
                                stringResource(R.string.result_wrong_dish), onWrongDish,
                                Modifier.align(Alignment.CenterHorizontally),
                                weight = androidx.compose.ui.text.font.FontWeight.Normal,
                                textSize = com.pbl4.food.v2.ui.components.BumpScale.sp(0.061f, 18f, 24f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tên món tự co chữ (spec 1.14): thử 44sp → 26sp cho vừa 1 dòng; không vừa thì 2 dòng, cỡ lớn nhất vừa.
 * Đo bằng TextMeasurer nên tính cả cỡ chữ hệ thống người dùng đã phóng to.
 */
@Composable
private fun FoodName(name: String, modifier: Modifier = Modifier) {
    val base = BumpTheme.typography.display.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxWidthPx = constraints.maxWidth
        val (size, lines) = remember(name, maxWidthPx, base) {
            fun fits(sp: Int, maxLines: Int) = !measurer.measure(
                name,
                base.copy(fontSize = sp.sp, lineHeight = (sp * 1.15f).sp),
                maxLines = maxLines,
                constraints = Constraints(maxWidth = maxWidthPx),
            ).hasVisualOverflow
            val sizes = (44 downTo 26 step 2)
            sizes.firstOrNull { fits(it, 1) }?.let { it to 1 }
                ?: ((sizes.firstOrNull { fits(it, 2) } ?: 26) to 2)
        }
        Text(
            name,
            style = base.copy(fontSize = size.sp, lineHeight = (size * 1.15f).sp),
            color = BumpTheme.colors.ink,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Vùng ảnh: nền chàm, tia nắng vàng quanh sticker món, con dấu "đã nhận diện" ở góc trái. */
@Composable
private fun Hero(foodName: String, foodLang: String, height: Dp, coverUrl: String? = null) {
    val c = BumpTheme.colors
    val stickerSize = minOf(com.pbl4.food.v2.ui.components.BumpScale.w().dp * 0.62f, height * 0.95f) // cỡ L 0,62W
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds() // tia nắng dài không được vẽ lố xuống phần kem
            .background(c.indigo)
            .paperGrain(c.paper, alpha = 0.06f, seed = 71),
        contentAlignment = Alignment.Center,
    ) {
        // vòng tia nắng sun_rays (lượt D): lỗ giữa 0,47 ảnh -> ảnh 1,5 × sticker để tia lộ ra ngoài sticker, chân tia nằm dưới sticker
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.sun_rays), contentDescription = null,
            modifier = Modifier.requiredSize(stickerSize * 1.5f),
        )
        if (coverUrl != null && foodStickerRes(foodName) == null) {
            // món mới chưa có tranh: ảnh đại diện admin tải lên, cắt tròn, viền kem như sticker; đang tải / lỗi thì hiện bát mặc định
            RemoteImage(
                url = coverUrl,
                contentDescription = translatedText(foodName, foodLang),
                modifier = Modifier
                    .size(stickerSize * 0.9f)
                    .clip(CircleShape)
                    .border(6.dp, c.paper, CircleShape),
                placeholder = { FoodSticker(contentDescription = foodName, size = stickerSize, sourceLanguage = foodLang) },
            )
        } else {
            FoodSticker(contentDescription = foodName, size = stickerSize, sourceLanguage = foodLang)
        }
        VerifiedSeal(
            contentDescription = stringResource(R.string.cd_recognized),
            size = height * 0.22f,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 16.dp),
        )
    }
}

// ---------- dữ liệu giả cho @Preview (tên món là dữ liệu từ DB, không nằm trong strings.xml) ----------

internal val PreviewResult = ResultUiState(
    scanId = 1,
    results = listOf(
        Candidate("Bún bò Huế", 0.87f),
        Candidate("Bún mắm", 0.06f),
        Candidate("Bún riêu", 0.04f),
        Candidate("Phở", 0.02f),
        Candidate("Mì Quảng", 0.01f),
    ),
)

@Composable
private fun ResultPreview(state: ResultUiState = PreviewResult) {
    BumpTheme {
        ResultScreen(state, onBack = {}, onDetails = {}, onShowStores = {}, onNotifications = {}, onSelectTab = {}, hasNewNotification = true)
    }
}

// Bộ máy kiểm tra bắt buộc (spec 1.14). Preview không có thanh trạng thái thật nên header chỉ cao 64dp;
// trên máy thật header = thanh trạng thái + 64dp.

@Preview(name = "1 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun ResultPreviewSmall() = ResultPreview()

@Preview(name = "2 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun ResultPreviewCommon() = ResultPreview()

@Preview(name = "3 · Lớn 412×915", widthDp = 412, heightDp = 915)
@Composable
private fun ResultPreviewLarge() = ResultPreview()

@Preview(name = "4 · Rất rộng 480×1000", widthDp = 480, heightDp = 1000)
@Composable
private fun ResultPreviewWide() = ResultPreview()

@Preview(name = "5 · Cỡ chữ 1,3 · 393×852", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun ResultPreviewFontScale() = ResultPreview()

@Preview(name = "6a · Tiếng Nhật 393×852", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun ResultPreviewJa() = ResultPreview()

@Preview(name = "6b · Tiếng Anh 393×852, tên dài", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun ResultPreviewEnLongName() = ResultPreview(
    PreviewResult.copy(results = listOf(Candidate("Bánh tráng nướng", 0.64f)) + PreviewResult.results.drop(1)),
)
