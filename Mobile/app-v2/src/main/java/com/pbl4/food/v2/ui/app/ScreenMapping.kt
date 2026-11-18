package com.pbl4.food.v2.ui.app

import com.pbl4.food.v2.data.FoodBrief
import com.pbl4.food.v2.data.FoodRegion
import com.pbl4.food.v2.data.FoodRegions
import com.pbl4.food.v2.data.Post
import com.pbl4.food.v2.data.Scan
import com.pbl4.food.v2.ui.community.FeedPost
import com.pbl4.food.v2.ui.profile.BookDish
import com.pbl4.food.v2.ui.profile.ScanItem
import com.pbl4.food.v2.ui.regions.RegionDish
import com.pbl4.food.v2.ui.regions.RegionsUiState

/**
 * Mã món "đã thử", mới nhất trước: món hạng 1 của các scan recognized (người dùng chốt 13/11).
 * HẠN CHẾ (ghi báo cáo): tính MỌI scan tài khoản xem được, kể cả lượt quét của khách khác ở camera kiosk mình sở hữu.
 * Scan chỉ có food_id nên cần [foods] để đổi sang mã món. [scans] phải xếp mới nhất trước (như GET /scans).
 */
fun triedLabelsNewestFirst(scans: List<Scan>, foods: List<FoodBrief>): List<String> {
    val labelOf = foods.associate { it.id to it.label }
    return scans.asSequence()
        .filter { it.recognized }
        .mapNotNull { s -> s.results.firstOrNull()?.foodId?.let { labelOf[it] } }
        .distinct()
        .toList()
}

/** Tên hiển thị khi DB chưa có món (chưa chạy seed): "bun_bo_hue" -> "Bun bo hue". */
fun fallbackName(label: String): String = label.replace('_', ' ').replaceFirstChar { it.uppercase() }

/** Trang 10: món của [region] theo bảng phân miền, món đã thử lên trước; tiến độ trên cả 30 món. */
fun buildRegions(region: FoodRegion, foods: List<FoodBrief>, triedNewestFirst: List<String>): RegionsUiState {
    val byLabel = foods.associateBy { it.label }
    val tried = triedNewestFirst.toSet()
    val labels = FoodRegions.byRegion.getValue(region)
    val dishes = labels
        .sortedByDescending { it in tried } // sắp xếp ổn định: giữ thứ tự bảng trong từng nhóm
        .map { l -> RegionDish(l, byLabel[l]?.name ?: fallbackName(l), byLabel[l]?.id, l in tried) }
    return RegionsUiState(
        region = region,
        dishes = dishes,
        triedCount = tried.count { FoodRegions.regionOf(it) != null },
        total = FoodRegions.total,
        highlightLabel = triedNewestFirst.firstOrNull { it in labels },
    )
}

/** Trang 11 tab Sách khám phá: đủ 30 món (Bắc -> Trung -> Nam), món đã thử lên trước. */
fun buildBook(foods: List<FoodBrief>, triedNewestFirst: List<String>): List<BookDish> {
    val byLabel = foods.associateBy { it.label }
    val tried = triedNewestFirst.toSet()
    return FoodRegion.entries.flatMap { FoodRegions.byRegion.getValue(it) }
        .sortedByDescending { it in tried }
        .map { l -> BookDish(l, byLabel[l]?.name ?: fallbackName(l), byLabel[l]?.id, l in tried) }
}

fun Scan.toItem(): ScanItem {
    val top = results.firstOrNull()
    return ScanItem(id, top?.name.orEmpty(), top?.foodId?.takeIf { it > 0 }, createdAtMillis, top?.confidence ?: 0f, recognized && top != null)
}

/** [myId] = người đang đăng nhập: bài của mình có nút ⋯ Sửa / Xoá (A4). */
fun Post.toFeed(myId: String? = null): FeedPost = FeedPost(
    id = id,
    author = author,
    avatarUrl = avatarUrl,
    createdAtMillis = createdAtMillis,
    imageUrl = images.firstOrNull(),
    caption = caption,
    reactions = reactions,
    myReaction = myReaction,
    commentCount = commentCount,
    mine = myId != null && userId == myId,
)
