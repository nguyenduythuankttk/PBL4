package com.pbl4.food

import java.io.Serializable
import java.math.BigDecimal
import java.text.Normalizer
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Khớp DTO của backend Go (Server/internal/*/dto.go)

data class Store(
    val id: Long,
    val name: String,
    val address: String,
    val phone: String?,
    val images: List<String>,
    val lat: Double,
    val lng: Double,
    /** "HH:MM" */
    val openTime: String,
    val closeTime: String,
    /** backend tính theo giờ server */
    val isOpen: Boolean,
    val rating: Double,
    val ratingCount: Int,
)

data class Food(
    val id: Long,
    val name: String,
    val description: String?,
    val images: List<String>,
    val sizes: List<String>,
)

data class MenuItem(val foodId: Long, val foodName: String, val size: String, val price: BigDecimal, val available: Boolean)

data class Profile(val username: String, val email: String, val phone: String?, val avatarUrl: String?)

data class Page<T>(val items: List<T>, val total: Int)

data class Review(val id: Long, val userId: String, val score: Int, val comment: String?, val images: List<String>, val createdAt: String)
data class SearchEntry(val id: Long, val keyword: String, val createdAt: String)
data class ScanGuess(val foodId: Long, val foodName: String, val confidence: Double)
data class ScanItem(val id: Long, val imageUrl: String, val fromCamera: Boolean, val createdAt: String, val results: List<ScanGuess>)

/** Danh sách công khai; chỉ tải giá/quán bán khi mở chi tiết món. */
data class Catalog(val stores: List<Store>, val foods: List<FoodHit>)

/** Một điểm trên bản đồ; Serializable để rememberSaveable giữ được */
data class Place(val lat: Double, val lng: Double, val address: String?) : Serializable

/** Khoảng cách đường chim bay (công thức haversine), đơn vị mét */
fun distanceMeters(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
    val dLat = Math.toRadians(bLat - aLat)
    val dLng = Math.toRadians(bLng - aLng)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * sin(dLng / 2).pow(2)
    return 2 * 6_371_000.0 * asin(sqrt(h))
}

fun Place.distanceTo(s: Store) = distanceMeters(lat, lng, s.lat, s.lng)

/** Một quán bán một size của món */
data class Offer(val store: Store, val size: String, val price: BigDecimal, val available: Boolean)

data class FoodHit(val foodId: Long, val name: String, val offers: List<Offer>, val offersLoaded: Boolean = true) {
    val minPrice: BigDecimal? get() = offers.filter { it.available }.minOfOrNull { it.price }
    val maxPrice: BigDecimal? get() = offers.filter { it.available }.maxOfOrNull { it.price }
    val storeCount: Int get() = offers.distinctBy { it.store.id }.size
}

/** Gom menu của các quán thành danh sách món, món có nhiều quán bán đứng trước */
fun groupOffers(menus: List<Pair<Store, List<MenuItem>>>): List<FoodHit> =
    menus.flatMap { (store, items) -> items.map { it to Offer(store, it.size, it.price, it.available) } }
        .groupBy { it.first.foodId }
        .map { (id, rows) -> FoodHit(id, rows.first().first.foodName, rows.map { it.second }) }
        .sortedWith(compareByDescending<FoodHit> { it.storeCount }.thenBy { it.name })

/** Bỏ dấu tiếng Việt để "pho" khớp "Phở", "dau" khớp "Đậu" */
fun String.fold(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').trim()

fun matches(name: String, query: String): Boolean = name.fold().contains(query.fold())

private val vi = Locale.forLanguageTag("vi-VN")

fun formatPrice(p: BigDecimal): String = NumberFormat.getIntegerInstance(vi).format(p) + "đ"

fun formatRating(r: Double): String = String.format(vi, "%.1f", r)

fun formatDistance(m: Double): String = if (m < 1000) "${m.roundToInt()} m" else String.format(vi, "%.1f km", m / 1000)

/** URL trỏ tới IP mạng nội bộ (10.x, 172.16-31.x, 192.168.x, 169.254.x), vd backend dev 10.0.2.2 */
fun isLocalNetworkUrl(url: String): Boolean =
    Regex("""^\w+://(10\.|192\.168\.|169\.254\.|172\.(1[6-9]|2\d|3[01])\.)""").containsMatchIn(url)

/** "0901234567" -> "+84901234567" (backend yêu cầu E.164) */
fun toE164(phone: String): String {
    val digits = phone.filter { it.isDigit() || it == '+' }
    return when {
        digits.startsWith("+") -> digits
        digits.startsWith("84") -> "+$digits"
        digits.startsWith("0") -> "+84" + digits.drop(1)
        else -> digits
    }
}
