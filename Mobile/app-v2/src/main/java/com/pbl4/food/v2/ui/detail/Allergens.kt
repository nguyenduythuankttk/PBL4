package com.pbl4.food.v2.ui.detail

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.pbl4.food.v2.R
import java.util.Locale

/**
 * Mã dị ứng (HOP-DONG-DA-NGON-NGU mục 3) -> chuỗi `allergen_<mã>` trong strings_allergens.xml (file sinh từ i18n/ui.tsv).
 * Server chỉ trả mã; mã lạ trả null.
 */
@StringRes
fun allergenRes(code: String): Int? = when (code) {
    "peanut" -> R.string.allergen_peanut
    "shellfish" -> R.string.allergen_shellfish
    "fish" -> R.string.allergen_fish
    "egg" -> R.string.allergen_egg
    "milk" -> R.string.allergen_milk
    "gluten" -> R.string.allergen_gluten
    "soy" -> R.string.allergen_soy
    "sesame" -> R.string.allergen_sesame
    "fish_sauce" -> R.string.allergen_fish_sauce
    else -> null
}

/**
 * Tên dị ứng theo ngôn ngữ NỘI DUNG [lang] đang xem ở Trang 6 (có thể khác ngôn ngữ app): đọc chuỗi trong values-[lang].
 * Mã lạ (server thêm mã mới trước app) hiện nguyên mã, không giấu: thông tin dị ứng thà thô còn hơn mất.
 */
fun allergenNames(context: Context, codes: List<String>, lang: String): List<String> {
    if (codes.isEmpty()) return emptyList()
    val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
    val res = context.createConfigurationContext(config).resources
    return codes.map { code -> allergenRes(code)?.let(res::getString) ?: code }
}
