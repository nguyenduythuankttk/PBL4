package com.pbl4.food.v2.data

import com.pbl4.food.v2.ui.components.Candidate
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Một lần nhận diện (GET /scans, docs/api-thay-doi-11-2026.txt mục 1). [results] đã xếp theo confidence giảm dần.
 * [recognized] = món hạng 1 đạt [threshold]; [framesConfirmed] = số khung đã chốt (luồng stream), null = chụp 1 ảnh.
 */
data class Scan(
    val id: Long,
    val deviceId: Long?,
    val imageUrl: String?,
    val results: List<Candidate>,
    val recognized: Boolean,
    val threshold: Float,
    val framesConfirmed: Int?,
    val createdAtMillis: Long?,
)

/** Món ăn (GET /foods/:id). API hiện chưa có thành phần, dị ứng, bản dịch (Cần backend). */
data class Food(val id: Long, val name: String, val description: String?, val imageUrls: List<String>)

/** Camera ESP32 (GET /devices). [lastSeenAtMillis] = lần heartbeat gần nhất (ESP gửi mỗi 60 giây). */
data class Device(val id: Long, val name: String, val lastSeenAtMillis: Long?) {
    /** Còn kết nối nếu heartbeat trong 150 giây gần đây (2 lần heartbeat + dư). */
    fun isOnline(nowMillis: Long): Boolean = lastSeenAtMillis != null && nowMillis - lastSeenAtMillis < ONLINE_WINDOW_MS

    companion object {
        const val ONLINE_WINDOW_MS = 150_000L
    }
}

internal fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else optString(key)

internal fun parseScan(o: JSONObject): Scan {
    val items = o.optJSONArray("results") ?: JSONArray()
    val results = (0 until items.length()).map { i ->
        val r = items.getJSONObject(i)
        Candidate(name = r.optString("food_name"), confidence = r.optDouble("confidence", 0.0).toFloat(), foodId = r.optLong("food_id"))
    }
    return Scan(
        id = o.getLong("scan_id"),
        deviceId = if (o.isNull("device_id")) null else o.optLong("device_id"),
        imageUrl = o.stringOrNull("image_url")?.takeIf { it.isNotBlank() },
        results = results,
        recognized = o.optBoolean("recognized", false),
        threshold = o.optDouble("threshold", 0.6).toFloat(),
        framesConfirmed = if (o.isNull("frames_confirmed") || !o.has("frames_confirmed")) null else o.optInt("frames_confirmed"),
        createdAtMillis = o.stringOrNull("created_at")?.let { parseServerTime(it) },
    )
}

internal fun parseFood(o: JSONObject): Food {
    val images = o.optJSONArray("images") ?: JSONArray()
    return Food(
        id = o.getLong("food_id"),
        name = o.optString("name"),
        description = o.stringOrNull("description")?.takeIf { it.isNotBlank() },
        imageUrls = (0 until images.length()).mapNotNull { images.optString(it).takeIf { s -> s.isNotBlank() } },
    )
}

internal fun parseDevice(o: JSONObject) = Device(
    id = o.getLong("device_id"),
    name = o.optString("name"),
    lastSeenAtMillis = o.stringOrNull("last_seen_at")?.let { parseServerTime(it) },
)

/**
 * Giờ Go trả về dạng RFC 3339, có thể kèm phần lẻ giây tới 9 chữ số: "2026-11-13T00:12:34.123456+07:00" hoặc "...Z".
 * Bỏ phần lẻ giây rồi đọc (SimpleDateFormat chạy được từ API 24). Sai định dạng trả null.
 */
fun parseServerTime(text: String): Long? = runCatching {
    val normalized = text.trim()
        .replace(Regex("""\.\d+"""), "")
        .replace(Regex("Z$"), "+00:00")
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        .parse(normalized)?.time
}.getOrNull()
