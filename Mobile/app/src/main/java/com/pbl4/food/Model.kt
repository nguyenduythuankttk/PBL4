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

/** id: ObjectId MongoDB (chuỗi 24 ký tự hex); author/avatar null khi tài khoản đã xoá; react + trả lời 1 lớp như bình luận */
data class Review(
    val id: String,
    val userId: String,
    val author: String?,
    val avatar: String?,
    val score: Int,
    val comment: String?,
    val images: List<String>,
    val createdAt: String,
    val reactions: Map<String, Int>,
    val reactionCount: Int,
    val myReaction: String?,
    val replies: List<Comment>,
)

/** Bài đăng (GET /posts). author/avatar null khi tài khoản đã xoá; reactions: loại -> số lượt; myReaction: react của mình */
data class Post(
    val id: String,
    val userId: String,
    val author: String?,
    val avatar: String?,
    val caption: String?,
    val images: List<String>,
    val reactions: Map<String, Int>,
    val reactionCount: Int,
    val myReaction: String?,
    val commentCount: Int,
    val createdAt: String,
)

/** Bình luận bài đăng hoặc trả lời (của bình luận / đánh giá); replies: trả lời 1 lớp bên dưới (cũ trước), trả lời thì rỗng */
data class Comment(
    val id: String,
    val userId: String,
    val author: String?,
    val avatar: String?,
    val content: String?,
    val images: List<String>,
    val createdAt: String,
    val reactions: Map<String, Int>,
    val reactionCount: Int,
    val myReaction: String?,
    val replies: List<Comment>,
)
data class SearchEntry(val id: Long, val keyword: String, val createdAt: String)
data class ScanGuess(val foodId: Long, val foodName: String, val confidence: Double)
/**
 * confirmedFoodId: món người dùng chốt là đúng (có thể không nằm trong results nếu AI đoán sai), web admin tính độ chính xác AI từ đây.
 * recognized: món đầu đạt ngưỡng tin cậy của server (AI_MIN_CONFIDENCE); false = "không nhận diện được".
 */
data class ScanItem(
    val id: Long, val imageUrl: String, val fromCamera: Boolean, val createdAt: String, val results: List<ScanGuess>, val confirmedFoodId: Long?,
    val recognized: Boolean,
)

/** Camera ESP32 mình sở hữu (role = owner) hoặc đã quét QR tham gia (member) */
data class Device(val id: Long, val name: String, val role: String, val lanIp: String?, val lastSeenAt: String?)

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

/**
 * Có thay vị trí người dùng bằng điểm GPS mới không: chỉ khi đang theo GPS (chưa chọn tay trong lần mở app này) và
 * chưa có vị trí, vị trí đang dùng không lấy từ GPS, chưa tra được địa chỉ, hoặc đã đi xa hơn 100 m (bỏ qua GPS chập chờn).
 * [fixAgeMs]: máy không định vị lại được nên trả vị trí cũ hơn 10 phút thì giữ vị trí đang lưu.
 */
fun shouldUseGpsFix(current: Place?, currentFromGps: Boolean, lat: Double, lng: Double, followGps: Boolean, fixAgeMs: Long = 0): Boolean =
    followGps && when {
        current == null -> true
        fixAgeMs > 10 * 60_000 -> false
        else -> !currentFromGps || current.address == null || distanceMeters(current.lat, current.lng, lat, lng) >= 100
    }

/** Hai điểm cách nhau dưới 20 m: coi là cùng một chỗ (GPS lệch, kéo bản đồ nhầm vài pixel) */
fun samePoint(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Boolean = distanceMeters(aLat, aLng, bLat, bLng) < 20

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
