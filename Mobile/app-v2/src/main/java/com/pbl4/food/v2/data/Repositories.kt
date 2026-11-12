package com.pbl4.food.v2.data

import org.json.JSONArray
import org.json.JSONObject

/** Kết quả nhận diện: chỉ đọc scan mà tài khoản được xem (chủ camera, hoặc thành viên từ lúc tham gia). */
class ScanRepository(private val auth: AuthRepository) {
    /** Scan mới nhất, null nếu chưa có scan nào. [deviceId] để lọc theo 1 camera. */
    suspend fun latest(deviceId: Long? = null): Scan? {
        val query = "/scans?page=1&size=1" + (deviceId?.let { "&device_id=$it" } ?: "")
        val items = (auth.authed("GET", query) as JSONObject).optJSONArray("items") ?: return null
        return if (items.length() == 0) null else parseScan(items.getJSONObject(0))
    }

    suspend fun get(id: Long): Scan = parseScan(auth.authed("GET", "/scans/$id") as JSONObject)
}

/** Món ăn: GET /foods/:id công khai, không cần đăng nhập. */
class FoodRepository(private val http: HttpClient) {
    suspend fun get(id: Long): Food = parseFood(http.call("GET", "/foods/$id") as JSONObject)
}

/** Camera của tài khoản (chủ + đã tham gia qua QR). */
class DeviceRepository(private val auth: AuthRepository) {
    suspend fun list(): List<Device> {
        val arr = auth.authed("GET", "/devices") as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { parseDevice(arr.getJSONObject(it)) }
    }
}
