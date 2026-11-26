package com.pbl4.food.v2.ui.components

import com.pbl4.food.v2.ui.i18n.translatedText
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.FoodNames
import com.pbl4.food.v2.ui.theme.BumpTheme
import java.text.Normalizer

/**
 * Mã món từ mã hoặc tên tiếng Việt: "bun_bo_hue" giữ nguyên; "Bún bò Huế" -> "bun_bo_hue" (bỏ dấu, đ -> d, nối "_").
 * Cùng quy tắc với labels_map.to_dish_code của AI service, nên khớp cột foods.label.
 */
fun foodLabelOf(text: String): String {
    val t = text.trim().lowercase()
    if (Regex("^[a-z_]+$").matches(t)) return t
    val noMarks = Normalizer.normalize(t.replace('đ', 'd'), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return noMarks.replace(Regex("[^a-z0-9]+"), "_").trim('_')
}

/**
 * Mã món từ mã / tên ở BẤT KỲ ngôn ngữ nào: tra bảng tên đã gặp trong dữ liệu API trước ("Mì Quảng noodles" -> mi_quang,
 * A7), không có thì bỏ dấu tên tiếng Việt như cũ.
 */
fun foodKeyOf(text: String): String = FoodNames.labelOf(text) ?: foodLabelOf(text)

/** Sticker vẽ tay của 30 món (asset-food-1..5.png -> res/drawable-nodpi/food_*.webp). Món lạ trả null. */
@DrawableRes
fun foodStickerRes(label: String): Int? = when (foodKeyOf(label)) {
    "pho" -> R.drawable.food_pho
    "bun_bo_hue" -> R.drawable.food_bun_bo_hue
    "bun_rieu" -> R.drawable.food_bun_rieu
    "bun_mam" -> R.drawable.food_bun_mam
    "bun_thit_nuong" -> R.drawable.food_bun_thit_nuong
    "bun_dau_mam_tom" -> R.drawable.food_bun_dau_mam_tom
    "mi_quang" -> R.drawable.food_mi_quang
    "cao_lau" -> R.drawable.food_cao_lau
    "hu_tieu" -> R.drawable.food_hu_tieu
    "banh_canh" -> R.drawable.food_banh_canh
    "chao_long" -> R.drawable.food_chao_long
    "canh_chua" -> R.drawable.food_canh_chua
    "banh_xeo" -> R.drawable.food_banh_xeo
    "banh_khot" -> R.drawable.food_banh_khot
    "banh_can" -> R.drawable.food_banh_can
    "banh_trang_nuong" -> R.drawable.food_banh_trang_nuong
    "banh_mi" -> R.drawable.food_banh_mi
    "banh_pia" -> R.drawable.food_banh_pia
    "banh_beo" -> R.drawable.food_banh_beo
    "banh_bot_loc" -> R.drawable.food_banh_bot_loc
    "banh_cuon" -> R.drawable.food_banh_cuon
    "banh_duc" -> R.drawable.food_banh_duc
    "banh_gio" -> R.drawable.food_banh_gio
    "banh_chung" -> R.drawable.food_banh_chung
    "banh_tet" -> R.drawable.food_banh_tet
    "com_tam" -> R.drawable.food_com_tam
    "xoi_xeo" -> R.drawable.food_xoi_xeo
    "ca_kho_to" -> R.drawable.food_ca_kho_to
    "goi_cuon" -> R.drawable.food_goi_cuon
    "nem_chua" -> R.drawable.food_nem_chua
    else -> null
}

/**
 * 11 món sticker vẽ trong bát / tô / niêu -> sticker khóa là bát trống; 19 món còn lại vẽ trên đĩa, lá, rổ -> đĩa trống.
 * Phân loại theo chính tranh sticker (14/11, ghi trong khung-con-thieu.md).
 */
private val BowlFoods = setOf(
    "banh_canh", "bun_bo_hue", "bun_mam", "bun_rieu", "canh_chua", "cao_lau", "chao_long", "hu_tieu", "mi_quang", "pho", "ca_kho_to",
)

/**
 * Sticker món (spec 1.5): tranh vẽ tay có sẵn viền kem (asset-food-*). [food] = mã hoặc tên món; null thì lấy theo [contentDescription].
 * [contentDescription] là tên món như API trả, được dịch tại đây từ [sourceLanguage] (tiếng của tên đó, mặc định vi);
 * không truyền câu đã dịch/định dạng vào tham số này.
 * [untried] = sticker khóa: bát / đĩa trống nét chì (bowl_empty / plate_empty, lượt C), không lộ món.
 * Món ngoài 30 lớp: icon tô vẽ tay trong nền tròn kem (không vẽ món bằng code, quy tắc 0A).
 */
@Composable
fun FoodSticker(
    contentDescription: String,
    modifier: Modifier = Modifier,
    painter: Painter? = null,
    size: Dp = 200.dp,
    untried: Boolean = false,
    food: String? = null,
    sourceLanguage: String = "vi",
) {
    val c = BumpTheme.colors
    // Keep the original name for asset lookup; only the spoken label is translated.
    val label = translatedText(contentDescription, sourceLanguage)
    val key = food ?: contentDescription
    val res = foodStickerRes(key)
    val filter = if (untried) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    Box(
        modifier
            .size(size)
            .alpha(if (untried && res == null) 0.25f else 1f)
            .semantics { this.contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        when {
            // món đã biết nhưng chưa thử: bát / đĩa trống nét chì, KHÔNG lộ tranh món
            untried && res != null -> Image(
                painterResource(if (foodKeyOf(key) in BowlFoods) R.drawable.bowl_empty else R.drawable.plate_empty),
                null, contentScale = ContentScale.Fit, modifier = Modifier.size(size), // cùng cỡ ô sticker (S/M), ảnh không có viền trắng
            )
            painter != null -> Image(painter, null, contentScale = ContentScale.Fit, colorFilter = filter, modifier = Modifier.size(size))
            res != null -> {
                // bóng mềm vẽ từ chính ảnh sticker (tô mực 18%, lệch 1,5dp, mờ 3dp; Android 12+ mới mờ được)
                if (!untried) Image(
                    painterResource(res), null, contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(c.ink.copy(alpha = 0.18f)),
                    modifier = Modifier.size(size).offset(x = 1.5.dp, y = 1.5.dp).blur(3.dp, BlurredEdgeTreatment.Unbounded),
                )
                Image(painterResource(res), null, contentScale = ContentScale.Fit, colorFilter = filter, modifier = Modifier.size(size))
            }
            else -> Box(Modifier.size(size * 0.9f).background(c.paper, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(BumpIcons.Bowl), contentDescription = null, tint = c.ink, modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A2526)
@Composable
private fun FoodStickerPreview() {
    BumpTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FoodSticker("Bún bò Huế", size = 120.dp)
            FoodSticker("Bún bò Huế", size = 120.dp, untried = true)
            FoodSticker("Món lạ", size = 120.dp)
        }
    }
}
