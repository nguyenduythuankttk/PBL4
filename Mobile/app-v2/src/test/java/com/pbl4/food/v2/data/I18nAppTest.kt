package com.pbl4.food.v2.data

import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.ContentLang
import com.pbl4.food.v2.ui.components.foodKeyOf
import com.pbl4.food.v2.ui.components.foodStickerRes
import com.pbl4.food.v2.ui.detail.allergenRes
import com.pbl4.food.v2.ui.detail.vegetarianRes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** A7: đa ngôn ngữ phía app (HOP-DONG-DA-NGON-NGU mục 4, 6). */
class I18nAppTest {
    private val savedLocale = Locale.getDefault()

    @After
    fun restore() {
        Locale.setDefault(savedLocale)
        FoodNames.clear()
    }

    @Test
    fun requestCodeFollowsAppLanguageAndFallsBackToVi() {
        Locale.setDefault(Locale.JAPAN)
        assertEquals("ja", AppLanguage.requestCode())
        Locale.setDefault(Locale.forLanguageTag("en-GB"))
        assertEquals("en", AppLanguage.requestCode())
        Locale.setDefault(Locale.FRANCE) // ngoài 3 thứ tiếng
        assertEquals("vi", AppLanguage.requestCode())
    }

    @Test
    fun contentLangOfUnknownOrOldServerIsVi() {
        assertEquals(ContentLang.EN, ContentLang.of("en"))
        assertEquals(ContentLang.VI, ContentLang.of(null)) // server cũ chưa trả "lang"
        assertEquals(ContentLang.VI, ContentLang.of("fr"))
    }

    @Test
    fun pickNameFallsBackToVietnamese() {
        val names = mapOf("vi" to "Bún bò Huế", "en" to "Hue beef noodle soup", "ja" to "")
        assertEquals("Hue beef noodle soup", pickName(names, "en"))
        assertEquals("Bún bò Huế", pickName(names, "ja")) // ja rỗng -> lùi vi, không bao giờ rỗng
        assertNull(pickName(emptyMap(), "en"))
    }

    @Test
    fun stickerFoundFromEnglishAndJapaneseNamesOnceSeen() {
        assertNull(foodStickerRes("Mì Quảng noodles")) // chưa gặp: bỏ dấu ra "mi_quang_noodles" -> không có sticker
        FoodNames.remember("Mì Quảng noodles", "mi_quang")
        FoodNames.remember("ミークアン", "mi_quang")
        assertEquals("mi_quang", foodKeyOf("mì quảng NOODLES "))
        assertEquals(R.drawable.food_mi_quang, foodStickerRes("ミークアン"))
        assertEquals(R.drawable.food_pho, foodStickerRes("Phở")) // tên tiếng Việt vẫn chạy như cũ
    }

    @Test
    fun allergenCodesMapToStrings() {
        assertEquals(R.string.allergen_fish_sauce, allergenRes("fish_sauce"))
        assertNull(allergenRes("durian")) // mã lạ: Trang 6 hiện nguyên mã
        listOf("peanut", "shellfish", "fish", "egg", "milk", "gluten", "soy", "sesame", "fish_sauce")
            .forEach { assertTrue(it, allergenRes(it) != null) }
    }

    @Test
    fun vegetarianCodesMapToStrings() {
        assertEquals(R.string.detail_veg_yes, vegetarianRes("yes"))
        assertEquals(R.string.detail_veg_no, vegetarianRes("no"))
        assertEquals(R.string.detail_veg_depends, vegetarianRes("depends"))
        assertNull(vegetarianRes(null)) // server chưa có thông tin chay: Trang 6 không hiện dòng chay
        assertNull(vegetarianRes("vegan")) // mã lạ cũng không hiện
    }

    @Test
    fun fakeTranslationFollowsContractFallback() {
        val server = Food(3, "Mì Quảng", "mô tả", emptyList(), label = "mi_quang")
        val ja = FakeFoodI18n.apply(server, "ja")
        assertEquals("ja", ja.lang)
        assertEquals("ミークアン", ja.name)
        assertEquals(listOf("peanut", "shellfish", "fish_sauce"), ja.allergens)
        val bbh = FakeFoodI18n.apply(Food(1, "Bún bò Huế", null, emptyList()), "ja") // server cũ: không có label, thiếu ja
        assertEquals("vi", bbh.lang)
        assertEquals("Bún bò Huế", bbh.name)
        assertEquals("bun_bo_hue", bbh.label)
        val other = FakeFoodI18n.apply(Food(9, "Phở", null, emptyList()), "en")
        assertEquals("vi", other.lang) // món không có trong bảng giả: coi như chỉ có tiếng Việt
    }

    @Test
    fun scanNameLanguageIsViWhenServerFilledTheGapWithVietnamese() {
        assertEquals("en", pickNameLang(mapOf("vi" to "Phở", "en" to "Pho noodle soup"), "en")) // tên đã dịch: không dịch chồng
        assertEquals("vi", pickNameLang(mapOf("vi" to "Bún bò Huế", "ja" to "Bún bò Huế"), "ja")) // server lùi về vi
        assertEquals("vi", pickNameLang(mapOf("vi" to "Phở", "en" to ""), "en")) // ô rỗng: pickName lùi vi
        assertEquals("vi", pickNameLang(mapOf("vi" to "Phở"), "vi"))
        assertEquals("vi", pickNameLang(emptyMap(), "ja"))
    }

    @Test
    fun onlyVietnameseCopiesInValuesEnJaGoToMachineTranslation() {
        assertTrue(isVietnameseCopy("Quên mật khẩu?", "Quên mật khẩu?", "en")) // ô en trống: values-en chép y tiếng Việt
        assertTrue(isVietnameseCopy("Đà Nẵng", "Đà Nẵng", "ja-JP")) // chỉ có đ/Đ cũng tính
        assertTrue(isVietnameseCopy("Phở", "Phở", "en")) // cố ý giống nhưng có dấu: vẫn dịch máy (giới hạn đã ghi)
        assertFalse(isVietnameseCopy("Log in", "Đăng nhập", "en")) // có bản dịch sẵn
        for (same in listOf("Email", "Check-in", "%1\$d m", "%1\$d%%", "0901 234 567")) {
            assertFalse(same, isVietnameseCopy(same, same, "en-US")) // cố ý giống: dùng luôn, không cần mạng
        }
        // Ngôn ngữ không có values-<lang>: Android lùi về values/ tiếng Việt, câu không dấu cũng phải dịch máy như trước.
        assertTrue(isVietnameseCopy("Xong", "Xong", "fr-FR"))
        assertTrue(isVietnameseCopy("Trung", "Trung", "zh-Hant-TW"))
    }
}
