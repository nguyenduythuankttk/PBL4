package com.pbl4.food.v2.ui.detail

import com.pbl4.food.v2.ui.components.BumpIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.AllergyBanner
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.ContentLang
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.LanguageChips
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Dữ liệu Trang 6 theo HOP-DONG-DA-NGON-NGU mục 4.2 (A7): GET /foods/:id?lang= trả tên, mô tả, thành phần theo ngôn ngữ
 * (thiếu thì lùi tiếng Việt), dị ứng là mã. Server chưa có đa ngôn ngữ thì mọi thứ là tiếng Việt, thành phần / dị ứng rỗng.
 * Mọi chữ dưới đây đã theo ngôn ngữ [lang]. [stickerKey]: mã món (hoặc tên tiếng Việt) để chọn sticker, vì [name] có thể
 * là tiếng Anh / Nhật.
 */
@Immutable
data class FoodDetailUiState(
    val foodId: Long,
    val name: String,
    val lang: ContentLang,
    val description: String?,
    val ingredients: List<String>,
    /** Tên chất gây dị ứng đã theo ngôn ngữ. Rỗng = chưa có thông tin: dải vẫn hiện "Chưa có thông tin dị ứng" (spec 1.15). */
    val allergens: List<String>,
    val isSaved: Boolean,
    /** Chữ chay / không chay đã theo ngôn ngữ (Q8). null = server chưa có thông tin: không hiện dòng này. */
    val vegetarian: String? = null,
    /** Ngôn ngữ người dùng chọn. Khác [lang] (ngôn ngữ API trả về) = món chưa có bản dịch, API trả tiếng Việt. */
    val requestedLang: ContentLang = lang,
    val stickerKey: String = name,
) {
    val missingTranslation: Boolean get() = requestedLang != lang
}

/** Chiều cao hàng chọn ngôn ngữ (vùng chạm tối thiểu 48dp, spec 1.4). */
private val ChipsHeight = 48.dp

/**
 * Trang 6 — Chi tiết món (mockup bump-dot-A.png, khung phải). Bố cục theo bề ngang W (spec 1.14, số đo ở
 * khung-con-thieu.md): header = thanh trạng thái + 64dp (1 : 2 : 1); khối tranh 0,86W, không quá 42% chiều cao
 * màn, máy ngắn co tới 0,55W; hàng VI / EN / JA nằm vắt ngang mép dưới khối tranh như mockup; lề 5% W
 * (tối thiểu 16dp); khoảng dư chia đều; thanh dưới dính đáy; máy ngắn thì phần giữa cuộn được.
 * [onSelectLang]: đổi ngôn ngữ NỘI DUNG món (gọi lại API với ?lang=), không đổi ngôn ngữ của app.
 */
@Composable
fun FoodDetailScreen(
    state: FoodDetailUiState,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onSelectLang: (ContentLang) -> Unit,
    onFindStores: () -> Unit,
    onSelectTab: (BumpTab) -> Unit,
    modifier: Modifier = Modifier,
    onNotifications: () -> Unit = {},
    hasNewNotification: Boolean = false,
) {
    val c = BumpTheme.colors
    val d = BumpTheme.dimens
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val heroH = max(w * 0.55f, min(w * 0.86f, maxHeight * 0.42f))
        val side = max(w * 0.05f, 16.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = state.name,
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                    // Theo mockup (spec 1.15, 13/11): khối phải có 2 icon, tim lưu món + chuông thông báo
                    end = listOf(
                        HeaderAction(
                            if (state.isSaved) BumpIcons.Heart else BumpIcons.Heart,
                            stringResource(if (state.isSaved) R.string.cd_unsave_food else R.string.cd_save_food),
                            onToggleSave,
                        ),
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
                    // Khối tranh + hàng ngôn ngữ vắt ngang mép dưới (nửa trên nằm trên nền vàng)
                    Box {
                        Column {
                            Hero(state.name, state.stickerKey, heroH)
                            Spacer(Modifier.height(ChipsHeight / 2))
                        }
                        LanguageChips(
                            selected = state.requestedLang,
                            onSelect = onSelectLang,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = side),
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = (viewportH - heroH - ChipsHeight / 2).coerceAtLeast(0.dp))
                            .padding(horizontal = side, vertical = d.blockGap / 2),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val gap = Modifier.padding(vertical = d.blockGap / 2)
                        // Chưa có bản dịch (spec 1.15): nội dung tiếng Việt + 1 dòng nhỏ ngay dưới hàng VI / EN / JA
                        val description: @Composable () -> Unit = {
                            state.description?.let {
                                // mockup: chữ mô tả ~20sp, lớn hơn cỡ Body 16sp
                                Text(it, style = BumpTheme.typography.body.copy(fontSize = 20.sp, lineHeight = 26.sp), color = c.ink)
                            }
                        }
                        Column(gap) {
                            if (state.missingTranslation) {
                                Text(
                                    stringResource(R.string.detail_no_translation),
                                    style = BumpTheme.typography.caption,
                                    color = c.moss,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            description()
                        }
                        if (state.ingredients.isNotEmpty()) Ingredients(state.ingredients, gap)
                        // Q8: 1 dòng chữ, kiểu chữ có sẵn (chưa có mockup riêng cho chay), ngay trên dải dị ứng
                        state.vegetarian?.let { Text(it, style = BumpTheme.typography.heading, color = c.moss, modifier = gap) }
                        // Không ẩn dải khi chưa có thông tin dị ứng (spec 1.15): dải hiện "Chưa có thông tin dị ứng"
                        AllergyBanner(state.allergens, gap)
                        BumpButton(
                            text = stringResource(R.string.detail_find_stores),
                            onClick = onFindStores,
                            icon = BumpIcons.Pin,
                            modifier = gap.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Khối tranh: họa tiết rau củ pattern_herbs (K3, nền #EFC563 gần #EFC26D đo ở mockup) phủ kín, cắt giữa;
 * sticker món lớn ở giữa. Ảnh K3 chỉ liền mạch theo chiều ngang nên KHÔNG lặp dọc: 1 ô 1024px phóng theo bề ngang là đủ cao.
 */
@Composable
private fun Hero(foodName: String, stickerKey: String, height: androidx.compose.ui.unit.Dp) {
    val c = BumpTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(lerp(c.paper, c.sun, 0.8f)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.pattern_herbs), contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize(),
        )
        FoodSticker(contentDescription = foodName, size = minOf(com.pbl4.food.v2.ui.components.BumpScale.w().dp * 0.7f, height * 0.95f), food = stickerKey)
    }
}

/**
 * Hàng thành phần: icon tròn 52dp + tên dưới. Tối đa 5 thì trải đều hết bề ngang như mockup;
 * nhiều hơn thì vuốt ngang. Tranh ing_* (25 nguyên liệu); nguyên liệu ngoài danh sách mới dùng vòng tròn màu.
 */
@Composable
private fun Ingredients(items: List<String>, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val fills = listOf(c.sun, c.brick, c.moss, c.turmeric, c.paper)
    val label = stringResource(R.string.cd_ingredients, items.joinToString(stringResource(R.string.list_separator)))
    val fits = items.size <= 5
    Row(
        modifier
            .fillMaxWidth()
            .then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState()))
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalArrangement = if (fits) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, name ->
            Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val res = ingredientRes(name)
                if (res != null) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(res), contentDescription = null, modifier = Modifier.size(56.dp))
                else Box(
                    Modifier
                        .size(52.dp)
                        .background(fills[i % fills.size], CircleShape)
                        .handBorder(c.ink, CircleShape, seed = 110 + i),
                )
                Text(
                    name,
                    style = BumpTheme.typography.caption, // 12sp: "mắm ruốc" vừa 1 dòng như mockup
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/**
 * Tranh nguyên liệu (asset-ingredient-1/2.png, asset-ingredient-sa.png -> ing_*.webp) theo tên tiếng Việt bỏ dấu
 * ("thịt bò" -> thit_bo). Tên tiếng Anh / Nhật chưa khớp: chờ API trả mã nguyên liệu (Cần backend).
 */
private fun ingredientRes(name: String): Int? = when (com.pbl4.food.v2.ui.components.foodLabelOf(name)) {
    "bun" -> R.drawable.ing_bun
    "banh_pho" -> R.drawable.ing_banh_pho
    "mi" -> R.drawable.ing_mi
    "thit_bo" -> R.drawable.ing_thit_bo
    "cha_lua" -> R.drawable.ing_cha_lua
    "tom" -> R.drawable.ing_tom
    "cua" -> R.drawable.ing_cua
    "ca" -> R.drawable.ing_ca
    "trung" -> R.drawable.ing_trung
    "dau_phu" -> R.drawable.ing_dau_phu
    "sa" -> R.drawable.ing_sa
    "ot" -> R.drawable.ing_ot
    "hanh_la" -> R.drawable.ing_hanh_la
    "rau_thom" -> R.drawable.ing_rau_thom
    "gia" -> R.drawable.ing_gia
    "chanh" -> R.drawable.ing_chanh
    "toi" -> R.drawable.ing_toi
    "mam_ruoc" -> R.drawable.ing_mam_ruoc
    "nuoc_mam" -> R.drawable.ing_nuoc_mam
    "dau_phong" -> R.drawable.ing_dau_phong
    "xoi" -> R.drawable.ing_xoi
    "dau_xanh" -> R.drawable.ing_dau_xanh
    "la_chuoi" -> R.drawable.ing_la_chuoi
    "banh_trang" -> R.drawable.ing_banh_trang
    else -> null
}

// ---------- dữ liệu giả cho @Preview (nội dung món là dữ liệu từ DB, không nằm trong strings.xml) ----------

internal val PreviewDetailVi = FoodDetailUiState(
    foodId = 1,
    name = "Bún bò Huế",
    lang = ContentLang.VI,
    description = "Đặc sản Huế, cay nồng sả ớt.",
    ingredients = listOf("bún", "thịt bò", "sả", "ớt", "mắm ruốc"),
    allergens = listOf("mắm ruốc", "hải sản"),
    isSaved = false,
    vegetarian = "Không chay",
)

// TODO(dịch): bản EN / JA của nội dung món là dữ liệu giả để xem bố cục; nội dung thật do admin nhập.
internal val PreviewDetailJa = PreviewDetailVi.copy(
    name = "ブンボーフエ",
    lang = ContentLang.JA,
    description = "フエの名物。レモングラスと唐辛子の辛いスープ。",
    ingredients = listOf("米麺", "牛肉", "レモングラス", "唐辛子", "エビ味噌"),
    allergens = listOf("エビ味噌", "魚介類"),
    isSaved = true,
)

internal val PreviewDetailEn = PreviewDetailVi.copy(
    name = "Hue beef noodle soup",
    lang = ContentLang.EN,
    description = "A Hue specialty, spicy with lemongrass and chili.",
    ingredients = listOf("rice noodles", "beef", "lemongrass", "chili", "shrimp paste"),
    allergens = listOf("shrimp paste", "seafood"),
)

/**
 * Bản bấm thử được: trong Android Studio chọn preview này, bấm "Start Interactive Mode" rồi bấm VI / EN / JA
 * và nút tim. Dữ liệu giả, không gọi API.
 */
@Preview(name = "Bấm thử (interactive) 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun FoodDetailPreviewInteractive() {
    var lang by remember { mutableStateOf(ContentLang.VI) }
    var saved by remember { mutableStateOf(false) }
    val content = when (lang) {
        ContentLang.VI -> PreviewDetailVi
        ContentLang.EN -> PreviewDetailEn
        ContentLang.JA -> PreviewDetailJa
    }
    BumpTheme {
        FoodDetailScreen(
            content.copy(isSaved = saved),
            onBack = {},
            onToggleSave = { saved = !saved },
            onSelectLang = { lang = it },
            onFindStores = {},
            onSelectTab = {},
        )
    }
}

@Composable
private fun DetailPreview(state: FoodDetailUiState = PreviewDetailVi) {
    BumpTheme {
        FoodDetailScreen(state, onBack = {}, onToggleSave = {}, onSelectLang = {}, onFindStores = {}, onSelectTab = {})
    }
}

// Bộ máy kiểm tra bắt buộc (spec 1.14). Preview không có thanh trạng thái thật nên header chỉ cao 64dp.

@Preview(name = "1 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun FoodDetailPreviewSmall() = DetailPreview()

@Preview(name = "2 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun FoodDetailPreviewCommon() = DetailPreview()

@Preview(name = "3 · Lớn 412×915", widthDp = 412, heightDp = 915)
@Composable
private fun FoodDetailPreviewLarge() = DetailPreview()

@Preview(name = "4 · Rất rộng 480×1000", widthDp = 480, heightDp = 1000)
@Composable
private fun FoodDetailPreviewWide() = DetailPreview()

@Preview(name = "5 · Cỡ chữ 1,3 · 393×852", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun FoodDetailPreviewFontScale() = DetailPreview()

@Preview(name = "6a · Tiếng Nhật 393×852", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun FoodDetailPreviewJa() = DetailPreview(PreviewDetailJa)

@Preview(name = "6b · Tiếng Anh 393×852, 7 thành phần, chưa có thông tin dị ứng", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun FoodDetailPreviewEn() = DetailPreview(
    PreviewDetailEn.copy(
        allergens = emptyList(),
        ingredients = PreviewDetailEn.ingredients + listOf("herbs", "lime"),
    ),
)

/** Dữ liệu giả: khách chọn JA nhưng món chưa có bản dịch, API trả tiếng Việt; món chưa có thông tin dị ứng. */
internal val PreviewDetailMissing = PreviewDetailVi.copy(
    name = "Bánh tráng nướng Đà Lạt",
    requestedLang = ContentLang.JA,
    allergens = emptyList(),
)

@Preview(name = "7 · Chưa có bản dịch, chưa có thông tin dị ứng, tên dài 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun FoodDetailPreviewMissing() = DetailPreview(PreviewDetailMissing)
