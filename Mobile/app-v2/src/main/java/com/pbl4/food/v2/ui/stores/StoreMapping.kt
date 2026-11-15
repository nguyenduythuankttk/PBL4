package com.pbl4.food.v2.ui.stores

import androidx.compose.ui.geometry.Offset
import com.pbl4.food.v2.data.LatLng
import com.pbl4.food.v2.data.MenuItem
import com.pbl4.food.v2.data.Store
import com.pbl4.food.v2.data.distanceMeters
import com.pbl4.food.v2.data.hourLabel
import com.pbl4.food.v2.data.projectToBox

/**
 * Dữ liệu API -> Trang 8 (hàm thuần, có test). Lọc + sắp xếp theo [filter]:
 * - Gần nhất: khoảng cách tăng dần (chưa có vị trí thì theo đánh giá).
 * - Đánh giá cao: điểm giảm dần, cùng điểm thì nhiều lượt đánh giá hơn lên trước.
 * - Đang mở: chỉ quán is_open, rồi xếp như "Gần nhất".
 * Vị trí ghim trên bản đồ giữ chỗ tính từ tọa độ các quán + vị trí của tôi.
 */
internal fun buildNearbyStores(
    stores: List<Store>,
    me: LatLng?,
    filter: StoreFilter,
    foodName: String? = null,
): NearbyStoresUiState {
    val withDistance = stores.map { it to me?.let { m -> distanceMeters(m, LatLng(it.latitude, it.longitude)) } }
    val byRating = compareByDescending<Pair<Store, Int?>> { it.first.rating }.thenByDescending { it.first.ratingCount }
    val byDistance = if (me == null) byRating else compareBy<Pair<Store, Int?>> { it.second ?: Int.MAX_VALUE }
    val sorted = when (filter) {
        StoreFilter.Nearest -> withDistance.sortedWith(byDistance)
        StoreFilter.TopRated -> withDistance.sortedWith(byRating)
        StoreFilter.OpenNow -> withDistance.filter { it.first.isOpen }.sortedWith(byDistance)
    }
    val points = sorted.map { LatLng(it.first.latitude, it.first.longitude) } + listOfNotNull(me)
    val projected = projectToBox(points)
    val items = sorted.mapIndexed { i, (store, distance) ->
        NearbyStore(
            id = store.id,
            name = store.name,
            address = store.address,
            distanceMeters = distance,
            rating = store.rating,
            ratingCount = store.ratingCount,
            isOpen = store.isOpen,
            mapX = projected[i].first,
            mapY = projected[i].second,
        )
    }
    val mePoint = if (me != null) projected.last().let { Offset(it.first, it.second) } else null
    return NearbyStoresUiState(stores = items, filter = filter, foodName = foodName, me = mePoint)
}

/** Dữ liệu API -> Trang 9. Sticker: tối đa 3 món khác nhau, món đang bán lên trước. */
internal fun buildStoreCard(store: Store, menu: List<MenuItem>, isFavorite: Boolean, isCollected: Boolean, hours: (String, String) -> String) =
    StoreCardUiState(
        id = store.id,
        name = store.name,
        address = store.address,
        openHours = hours(hourLabel(store.openTime), hourLabel(store.closeTime)),
        isOpen = store.isOpen,
        rating = store.rating,
        ratingCount = store.ratingCount,
        imageUrl = store.imageUrls.firstOrNull(),
        // menu có 1 dòng / size: món còn ít nhất 1 size đang bán thì coi là còn
        dishes = menu.sortedByDescending { it.isAvailable }.distinctBy { it.foodId }.take(3)
            .map { d -> StoreDish(d.foodId, d.foodName, available = menu.any { it.foodId == d.foodId && it.isAvailable }) },
        isFavorite = isFavorite,
        isCollected = isCollected,
    )
