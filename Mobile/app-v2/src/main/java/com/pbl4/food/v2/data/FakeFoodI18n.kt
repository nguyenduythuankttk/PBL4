package com.pbl4.food.v2.data

/**
 * Bản dịch giả cho Trang 6 khi build `-PfakeApi=true` (HOP-DONG-DA-NGON-NGU mục 7: server chưa xong thì app làm trước
 * với dữ liệu giả). Món vẫn đọc từ server thật, sau đó đè nội dung theo hợp đồng mục 4.2 cho 2 món mẫu; món khác coi như
 * chỉ có tiếng Việt (để thấy dòng "Chưa có bản dịch"). Nội dung lấy từ ví dụ trong hợp đồng, KHÔNG phải bản dịch đã duyệt.
 */
object FakeFoodI18n {
    private class Entry(
        val names: Map<String, String>,
        val descriptions: Map<String, String>,
        val ingredients: Map<String, List<String>>,
        val allergens: List<String>,
        val vegetarian: String,
        val region: String,
    )

    private val table = mapOf(
        "mi_quang" to Entry(
            names = mapOf("vi" to "Mì Quảng", "en" to "Mì Quảng noodles", "ja" to "ミークアン"),
            descriptions = mapOf(
                "vi" to "Sợi mì vàng, ít nước dùng, tôm thịt và đậu phộng rang.",
                "en" to "Yellow rice noodles in a little broth with shrimp, pork and roasted peanuts.",
                "ja" to "少なめのスープに黄色い米麺、エビと豚肉、ローストピーナッツ。",
            ),
            ingredients = mapOf(
                "vi" to listOf("mì", "thịt heo", "tôm", "đậu phộng"),
                "en" to listOf("rice noodles", "pork", "shrimp", "peanuts"),
                "ja" to listOf("米麺", "豚肉", "エビ", "ピーナッツ"),
            ),
            allergens = listOf("peanut", "shellfish", "fish_sauce"),
            vegetarian = "no",
            region = "trung",
        ),
        "bun_bo_hue" to Entry(
            names = mapOf("vi" to "Bún bò Huế", "en" to "Hue beef noodle soup"), // cố ý thiếu ja
            descriptions = mapOf("vi" to "Đặc sản Huế, cay nồng sả ớt.", "en" to "A Hue specialty, spicy with lemongrass and chili."),
            ingredients = mapOf(
                "vi" to listOf("bún", "thịt bò", "sả", "ớt", "mắm ruốc"),
                "en" to listOf("rice noodles", "beef", "lemongrass", "chili", "shrimp paste"),
            ),
            allergens = listOf("shellfish", "fish_sauce"),
            vegetarian = "no",
            region = "trung",
        ),
    )

    /** Đè nội dung [food] (đọc từ server thật) theo [lang]; luật lùi về tiếng Việt giống server (mục 4.1). */
    fun apply(food: Food, lang: String): Food {
        val label = food.label ?: foodLabelGuess(food.name)
        val e = table[label] ?: return food.copy(lang = "vi", nameVi = food.nameVi ?: food.name, label = label)
        val used = if (e.names.containsKey(lang)) lang else "vi"
        return food.copy(
            label = label,
            name = e.names.getValue(used),
            nameVi = e.names.getValue("vi"),
            description = e.descriptions[used],
            lang = used,
            ingredients = e.ingredients[used].orEmpty(),
            allergens = e.allergens,
            vegetarian = e.vegetarian,
            region = e.region,
            availableLangs = e.names.keys.toList(),
        ).also { f -> e.names.values.forEach { FoodNames.remember(it, f.label) } }
    }

    /** GET /foods/:id của server cũ không có label: đoán từ tên tiếng Việt (cùng luật với foodLabelOf ở tầng giao diện). */
    private fun foodLabelGuess(name: String): String =
        java.text.Normalizer.normalize(name.trim().lowercase().replace('đ', 'd'), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
