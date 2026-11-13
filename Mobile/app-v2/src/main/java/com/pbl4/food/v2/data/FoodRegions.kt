package com.pbl4.food.v2.data

/** Ba miền của Trang 10. */
enum class FoodRegion { North, Central, South }

/**
 * Bảng phân miền 30 món của model AI (khóa = mã món, cột foods.label), người dùng duyệt 13/11/2026.
 * Xếp theo nơi xuất xứ / nơi nổi tiếng nhất; món có ở nhiều miền đã chọn 1 miền (lý do ở khung-con-thieu.md, Trang 10).
 * Cần backend: cột `region` trong bảng foods + trả trong GET /foods; khi có thì đọc từ API, bỏ bảng này.
 * Thứ tự trong từng miền = thứ tự sticker dọc chữ S (món đã thử được đưa lên trước, giữ thứ tự này).
 */
object FoodRegions {
    val byRegion: Map<FoodRegion, List<String>> = mapOf(
        FoodRegion.North to listOf(
            "pho", "bun_dau_mam_tom", "bun_rieu", "banh_cuon", "banh_chung", "banh_duc", "banh_gio", "xoi_xeo", "chao_long",
        ),
        FoodRegion.Central to listOf(
            "bun_bo_hue", "mi_quang", "cao_lau", "banh_beo", "banh_bot_loc", "banh_can", "banh_xeo", "banh_canh", "nem_chua",
            "banh_trang_nuong",
        ),
        FoodRegion.South to listOf(
            "com_tam", "hu_tieu", "banh_mi", "bun_mam", "canh_chua", "ca_kho_to", "banh_khot", "banh_pia", "banh_tet",
            "bun_thit_nuong", "goi_cuon",
        ),
    )

    private val regionOfLabel: Map<String, FoodRegion> =
        byRegion.flatMap { (region, labels) -> labels.map { it to region } }.toMap()

    /** Tổng số món trong bảng (30). */
    val total: Int = regionOfLabel.size

    /** Miền của món theo mã; mã lạ (món ngoài 30 lớp) trả null. */
    fun regionOf(label: String): FoodRegion? = regionOfLabel[label]
}
