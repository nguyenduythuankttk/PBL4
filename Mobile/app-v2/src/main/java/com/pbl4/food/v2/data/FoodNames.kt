package com.pbl4.food.v2.data

import java.util.concurrent.ConcurrentHashMap

/**
 * Bảng tra "tên món ở mọi ngôn ngữ -> mã món" (A7). Nhiều màn tìm sticker theo TÊN món (Trang 6, Tìm kiếm, kết quả quét,
 * check-in...); trước đây tên luôn là tiếng Việt nên bỏ dấu ra mã được. Khi server trả tên theo ngôn ngữ app
 * ("Mì Quảng noodles", "ミークアン") thì cách đó hỏng, nên mỗi lần đọc dữ liệu món có cả tên lẫn mã (GET /foods,
 * GET /foods/:id, `food.names` trong kết quả quét) app ghi lại vào đây; FoodSticker tra bảng này trước.
 * Chỉ sống trong bộ nhớ: mở app là GET /foods chạy lại (Ba miền, Hồ sơ, Tìm kiếm đều tải danh sách món).
 */
object FoodNames {
    private val labels = ConcurrentHashMap<String, String>()

    private fun key(name: String) = name.trim().lowercase()

    fun remember(name: String?, label: String?) {
        if (name.isNullOrBlank() || label.isNullOrBlank()) return
        labels[key(name)] = label
    }

    /** Mã món của [name] nếu đã gặp (mọi ngôn ngữ), null nếu chưa. */
    fun labelOf(name: String): String? = labels[key(name)]

    /** Chỉ dùng trong test. */
    internal fun clear() = labels.clear()
}

/**
 * Tên theo ngôn ngữ từ object `names` {"vi": ..., "en": ..., "ja": ...} (HOP-DONG-DA-NGON-NGU mục 4.2):
 * đúng [lang] nếu có, không thì tiếng Việt (nguyên tắc 4: lùi về vi, không bao giờ rỗng), không có nữa thì null.
 */
fun pickName(names: Map<String, String>, lang: String): String? =
    names[lang]?.takeIf { it.isNotBlank() } ?: names["vi"]?.takeIf { it.isNotBlank() }

/**
 * Tiếng của tên [pickName] chọn, để translatedText không dịch chồng. JSON quét món không có lang, và server điền tên vi
 * vào ô en/ja còn thiếu, nên tên trùng bản vi được coi là tiếng Việt (bản dịch cố ý trùng vi thì đi dịch máy như trước).
 */
fun pickNameLang(names: Map<String, String>, lang: String): String =
    if (pickName(names, lang)?.let { it != names["vi"] } == true) lang else "vi"
