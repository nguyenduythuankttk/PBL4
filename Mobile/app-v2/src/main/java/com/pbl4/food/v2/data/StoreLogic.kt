package com.pbl4.food.v2.data

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Tọa độ (độ). Dùng cho vị trí điện thoại và quán. */
data class LatLng(val latitude: Double, val longitude: Double)

/** Khoảng cách theo đường chim bay (công thức haversine, bán kính Trái Đất 6.371 km), làm tròn tới mét. */
fun distanceMeters(a: LatLng, b: LatLng): Int {
    val r = 6_371_000.0
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLng = Math.toRadians(b.longitude - a.longitude)
    val h = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLng / 2) * sin(dLng / 2)
    return (2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))).roundToInt()
}

/**
 * Giờ "HH:mm" của server sang kiểu viết của người Việt: "06:00" -> "6h", "06:30" -> "6h30", "24:00" -> "24h".
 * Sai định dạng: trả nguyên chuỗi.
 */
fun hourLabel(clock: String): String {
    val parts = clock.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return clock
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return clock
    return if (m == 0) "${h}h" else "${h}h" + m.toString().padStart(2, '0')
}

/**
 * Chiếu các tọa độ lên khung bản đồ giữ chỗ: trả (x, y) trong khoảng [pad, 1 - pad], bắc ở trên. Kinh độ nhân cos(vĩ độ)
 * để khoảng cách đông–tây không bị kéo giãn. Chỉ 1 điểm (hoặc mọi điểm trùng nhau) thì nằm giữa. Danh sách rỗng trả rỗng.
 * Khung bản đồ không vuông nên tỉ lệ 2 trục khác nhau: chỉ để thấy hướng tương đối, không đo được trên bản đồ giữ chỗ.
 */
fun projectToBox(points: List<LatLng>, pad: Float = 0.12f): List<Pair<Float, Float>> {
    if (points.isEmpty()) return emptyList()
    val k = cos(Math.toRadians(points.map { it.latitude }.average()))
    val xs = points.map { it.longitude * k }
    val ys = points.map { it.latitude }
    fun scale(v: Double, min: Double, max: Double): Float =
        if (max - min < 1e-9) 0.5f else (pad + (1 - 2 * pad) * ((v - min) / (max - min))).toFloat()
    val minX = xs.min()
    val maxX = xs.max()
    val minY = ys.min()
    val maxY = ys.max()
    return points.indices.map { i -> scale(xs[i], minX, maxX) to (1f - scale(ys[i], minY, maxY)) }
}
