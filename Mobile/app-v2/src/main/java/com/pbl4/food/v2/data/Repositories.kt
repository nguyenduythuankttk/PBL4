package com.pbl4.food.v2.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    /** Lượt bấm "Quét" gần nhất của máy quét (GET /devices/:id/latest, hợp đồng mục 4). Chỉ chủ / thành viên camera. */
    suspend fun deviceLatest(deviceId: Long): DeviceLatest {
        val o = auth.authed("GET", "/devices/$deviceId/latest") as JSONObject
        return DeviceLatest(o.optString("status", DeviceLatest.IDLE), o.stringOrNull("started_at"), o.optJSONObject("scan")?.let(::parseScan))
    }

    /** Lịch sử quét mới nhất trước: các trang GET /scans (tối đa 50 / trang), dừng khi hết hoặc đủ [maxPages] trang. */
    suspend fun recent(maxPages: Int = 6): List<Scan> {
        val out = mutableListOf<Scan>()
        for (page in 1..maxPages) {
            val items = (auth.authed("GET", "/scans?page=$page&size=50") as JSONObject).items()
            out += items.map(::parseScan)
            if (items.size < 50) break
        }
        return out
    }
}

/** Món ăn: GET /foods/:id công khai, không cần đăng nhập. */
class FoodRepository(private val http: HttpClient, private val fakeI18n: Boolean = false) {
    /**
     * [lang] = ngôn ngữ NỘI DUNG chọn ở hàng VI / EN / JA của Trang 6 (`?lang=` thắng header, HOP-DONG-DA-NGON-NGU 4.1);
     * null = theo ngôn ngữ app (header Accept-Language). [fakeI18n] (-PfakeApi=true): đè bản dịch giả [FakeFoodI18n].
     */
    suspend fun get(id: Long, lang: String? = null): Food {
        val food = parseFood(http.call("GET", "/foods/$id" + (lang?.let { "?lang=$it" } ?: "")) as JSONObject)
        return if (fakeI18n) FakeFoodI18n.apply(food, lang ?: AppLanguage.requestCode()) else food
    }
}

/** Camera của tài khoản (chủ + đã tham gia qua QR). */
class DeviceRepository(private val auth: AuthRepository) {
    suspend fun list(): List<Device> {
        val arr = auth.authed("GET", "/devices") as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { parseDevice(arr.getJSONObject(it)) }
    }

    /** Tạo lại khóa (chỉ chủ camera): khóa cũ hết hiệu lực, khóa mới chỉ trả 1 lần. */
    suspend fun rotateKey(id: Long): String = (auth.authed("POST", "/devices/$id/rotate-key") as JSONObject).getString("device_key")

    /** Tham gia camera bằng mã trong QR chia sẻ ("pbl4://devices/join?code=..."). */
    suspend fun join(code: String): Device = parseDevice(auth.authed("POST", "/devices/join", JSONObject().put("code", code)) as JSONObject)
}

/**
 * Quán: danh sách, chi tiết, menu công khai (không cần đăng nhập); yêu thích cần đăng nhập.
 * Server trả tối đa 30 quán / trang (xếp theo store_id) nên [list] đọc lần lượt mọi trang.
 */
class StoreRepository(private val http: HttpClient, private val auth: AuthRepository) {
    /** Mọi quán đang hiện. ponytail: tối đa MAX_PAGES × 30 quán, gọi tuần tự; nhiều hơn thì cần API trả theo khung bản đồ. */
    suspend fun list(): List<Store> {
        val all = mutableListOf<Store>()
        for (page in 1..MAX_PAGES) {
            val body = http.call("GET", "/stores?page=$page&size=$PAGE_SIZE") as JSONObject
            val items = body.items()
            all += items.map(::parseStore)
            if (items.size < PAGE_SIZE || all.size >= body.optLong("total")) break
        }
        return all
    }

    suspend fun get(id: Long): Store = parseStore(http.call("GET", "/stores/$id") as JSONObject)

    /** Tìm quán theo tên / địa chỉ (GET /stores?q=). */
    suspend fun search(q: String): List<Store> = (http.call("GET", "/stores?page=1&size=20&q=${enc(q)}") as JSONObject).items().map(::parseStore)

    suspend fun menu(id: Long): List<MenuItem> {
        val arr = when (val body = http.call("GET", "/stores/$id/menu")) {
            is JSONArray -> body
            is JSONObject -> body.optJSONArray("items") ?: JSONArray()
            else -> JSONArray()
        }
        return (0 until arr.length()).map { parseMenuItem(arr.getJSONObject(it)) }
    }

    /**
     * Quán có bán món [foodId]. Cần backend: `GET /stores?food_id=`. Tạm: đọc menu từng quán song song
     * (tối đa 30 lần gọi); quán đọc menu lỗi thì bỏ qua.
     */
    suspend fun withFood(foodId: Long): List<Store> = coroutineScope {
        list().map { store -> async { store.takeIf { s -> runCatching { menu(s.id) }.getOrDefault(emptyList()).any { it.foodId == foodId } } } }
            .awaitAll()
            .filterNotNull()
    }

    /** Có trong yêu thích không: GET trả 200 = có, 404 = không. */
    suspend fun isFavorite(id: Long): Boolean = try {
        auth.authed("GET", "/users/me/favorites/stores/$id")
        true
    } catch (e: ApiException) {
        if (e.status == 404) false else throw e
    }

    /** Thêm / bỏ yêu thích. Đã có (409) hoặc đã bỏ (404) coi như thành công. */
    suspend fun setFavorite(id: Long, favorite: Boolean) {
        try {
            if (favorite) auth.authed("POST", "/users/me/favorites/stores", JSONObject().put("store_id", id))
            else auth.authed("DELETE", "/users/me/favorites/stores/$id")
        } catch (e: ApiException) {
            if (!(favorite && e.status == 409) && !(!favorite && e.status == 404)) throw e
        }
    }

    companion object {
        const val PAGE_SIZE = 30
        private const val MAX_PAGES = 20
    }
}

/** 1 hàng bảng gợi ý món: các gợi ý cùng tên bỏ dấu đã gom lại ([key] dạng label, vd "bun_cha"); [mine] = tài khoản này đã gợi ý. */
data class FoodSuggestion(val key: String, val name: String, val count: Int, val mine: Boolean)

/** Gợi ý món chưa có trong danh mục (GET / POST /food-suggestions, cần đăng nhập). Admin thêm món trên web. */
class FoodSuggestionRepository(private val auth: AuthRepository) {
    suspend fun list(): List<FoodSuggestion> {
        val arr = auth.authed("GET", "/food-suggestions") as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { parse(arr.getJSONObject(it)) }
    }

    /** Gửi gợi ý, hoặc "Cũng muốn" 1 hàng có sẵn (gửi lại đúng tên). Đã gợi ý rồi thì server không đếm thêm. */
    suspend fun suggest(name: String, description: String? = null): FoodSuggestion {
        val body = JSONObject().put("name", name.trim())
        if (!description.isNullOrBlank()) body.put("description", description.trim())
        return parse(auth.authed("POST", "/food-suggestions", body) as JSONObject)
    }

    private fun parse(o: JSONObject) = FoodSuggestion(o.getString("key"), o.getString("name"), o.optInt("count"), o.optBoolean("mine"))
}
