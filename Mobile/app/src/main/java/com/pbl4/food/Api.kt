package com.pbl4.food

import android.os.SystemClock
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class ApiException(val status: Int, override val message: String) : Exception(message)

/** Gọi REST backend tại BuildConfig.API_URL/api/v1 */
object Api {
    private const val BASE = BuildConfig.API_URL + "/api/v1"

    private val messages = mapOf(
        "invalid email or password" to "Email hoặc mật khẩu không đúng.",
        "email already in use" to "Email này đã được dùng.",
        "phone already in use" to "Số điện thoại này đã được dùng.",
        "password must be at most 72 bytes" to "Mật khẩu tối đa 72 ký tự.",
        "invalid or expired otp" to "Mã xác thực sai hoặc đã hết hạn, gửi lại mã mới nhé.",
        "otp requested too recently" to "Vừa gửi mã rồi, đợi 1 phút rồi gửi lại nhé.",
        "store not found" to "Không tìm thấy quán.",
        "food not found" to "Không tìm thấy món.",
        "upload failed" to "Tải ảnh lên thất bại, thử lại sau nhé.",
        "images must be uploaded via /uploads" to "Ảnh phải được tải lên từ máy.",
        "invalid or expired code" to "Phiên đăng nhập đã hết hạn, thử lại nhé.",
        "invalid or expired share code" to "Mã QR không đúng hoặc đã hết hạn, nhờ chủ camera tạo mã mới.",
        "post not found" to "Bài đăng không còn nữa.",
        "comment not found" to "Bình luận không còn nữa hoặc bạn không có quyền sửa bình luận này.",
        "reply not found" to "Trả lời không còn nữa hoặc bạn không có quyền sửa trả lời này.",
        "review not found" to "Đánh giá không còn nữa.",
        "provide content or image_urls" to "Viết vài chữ hoặc thêm ảnh nhé.",
        "AI service unavailable" to "AI nhận diện đang tắt, thử lại sau nhé.",
        "email cannot be changed" to "Không đổi được email của tài khoản.",
        "too many requests" to "Thử quá nhiều lần, đợi 1 phút rồi thử lại nhé.",
    )

    /** Câu tiếng Việt cho mã lỗi server (dùng cả cho lỗi ESP32 chuyển lại từ server) */
    internal fun messageFor(raw: String): String? = messages[raw]

    private fun errorMessage(code: Int, body: String): String {
        val raw = runCatching { JSONObject(body).optString("error") }.getOrDefault("")
        return messages[raw] ?: when (code) {
            400 -> "Thông tin chưa hợp lệ, kiểm tra lại giúp mình."
            401 -> "Bạn cần đăng nhập lại."
            403 -> "Tài khoản không có quyền thực hiện thao tác này."
            404 -> "Không tìm thấy dữ liệu."
            409 -> "Dữ liệu bị trùng."
            else -> "Máy chủ đang gặp lỗi ($code). Thử lại sau nhé."
        }
    }

    /** image: gửi multipart field "image" (JPEG) thay cho body JSON */
    private suspend fun req(method: String, path: String, body: JSONObject? = null, token: String? = null, image: ByteArray? = null): Any? =
        withContext(Dispatchers.IO) {
            val conn = URL(BASE + path).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 8_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/json")
                if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                if (image != null) {
                    val boundary = "pbl4-${System.nanoTime()}"
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                    conn.outputStream.use {
                        it.write("--$boundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"image.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                        it.write(image)
                        it.write("\r\n--$boundary--\r\n".toByteArray())
                    }
                }
                val code = conn.responseCode
                val text = (if (code < 400) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code >= 400) throw ApiException(code, errorMessage(code, text))
                if (text.isBlank()) null else JSONTokener(text).nextValue()
            } catch (e: IOException) {
                Log.w("Api", "$method $path", e)
                throw ApiException(0, "Không kết nối được máy chủ. Kiểm tra mạng hoặc địa chỉ backend (${BuildConfig.API_URL}).")
            } finally {
                conn.disconnect()
            }
        }

    // ---------- phiên đăng nhập ----------

    private val refreshLock = Mutex()

    /** Gửi kèm access token; gặp 401 thì gia hạn bằng refresh token rồi thử lại 1 lần */
    private suspend fun authed(method: String, path: String, body: JSONObject? = null, image: ByteArray? = null): Any? {
        val used = Local.session ?: throw ApiException(401, "Bạn chưa đăng nhập.")
        val generation = Local.sessionGeneration
        try {
            return req(method, path, body, used.access, image).also { Local.requireSession(generation) }
        } catch (e: ApiException) {
            if (e.status != 401) throw e
        }
        val fresh = refreshLock.withLock {
            Local.requireSession(generation)
            val now = Local.session ?: throw ApiException(401, "Bạn chưa đăng nhập.")
            if (now.access != used.access) return@withLock now // request khác vừa gia hạn xong
            try {
                val tokens = req("POST", "/auth/refresh", JSONObject().put("refresh_token", now.refresh)) as JSONObject
                Local.requireSession(generation)
                saveTokens(tokens)
            } catch (e: ApiException) {
                if (e.status == 400 || e.status == 401) {
                    if (generation == Local.sessionGeneration) Local.clearSession()
                    throw ApiException(401, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.")
                }
                throw e
            }
        }
        Local.requireSession(generation)
        return req(method, path, body, fresh.access, image).also { Local.requireSession(generation) }
    }

    private fun saveTokens(o: JSONObject): Session =
        Session(o.getString("access_token"), o.getString("refresh_token")).also { Local.saveSession(it) }

    suspend fun login(email: String, password: String) {
        saveTokens(req("POST", "/auth/login", JSONObject().put("email", email).put("password", password)) as JSONObject)
    }

    /** Gửi mã OTP 6 số tới email, dùng cho register() */
    suspend fun sendOtp(email: String) {
        req("POST", "/auth/register/otp", JSONObject().put("email", email))
    }

    suspend fun register(username: String, email: String, password: String, phone: String?, otp: String) {
        val body = JSONObject().put("username", username).put("email", email).put("password", password).put("otp", otp)
        if (phone != null) body.put("phone", phone)
        saveTokens(req("POST", "/auth/register", body) as JSONObject)
    }

    suspend fun logout() {
        val s = Local.session ?: return
        Local.clearSession()
        // thu hồi refresh token, lỗi thì bỏ qua: phía máy đã đăng xuất
        runCatching { req("POST", "/auth/logout", JSONObject().put("refresh_token", s.refresh)) }
    }

    // Google / Facebook: mở trình duyệt, server chuyển về pbl4food://oauth?code=..., app đổi code + verifier lấy token
    // (RFC 8252 + PKCE, xem Server/internal/auth/mobile.go)

    private const val B64 = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP

    /** URL đăng nhập để mở trong trình duyệt; verifier lưu trên máy tới khi trình duyệt quay về app */
    fun oauthUrl(provider: String): String {
        val verifier = Base64.encodeToString(ByteArray(32).also(SecureRandom()::nextBytes), B64)
        Local.saveOAuthVerifier(verifier)
        val challenge = Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()), B64)
        return "$BASE/auth/oauth/$provider/login?app_challenge=$challenge"
    }

    suspend fun oauthExchange(code: String, verifier: String) {
        saveTokens(req("POST", "/auth/oauth/exchange", JSONObject().put("code", code).put("code_verifier", verifier)) as JSONObject)
    }

    suspend fun me(): Profile = (authed("GET", "/users/me") as JSONObject).let {
        Profile(it.getString("username"), it.getString("email"), it.str("phone"), it.str("avatar_url"))
    }

    /** Email không gửi: server không cho đổi (đổi tự do thì bị chiếm tài khoản qua đăng nhập Google) */
    suspend fun updateProfile(username: String, phone: String?, avatar: String?) {
        val body = JSONObject().put("username", username)
        // Backend currently treats null as "unchanged"; omit blank optional fields.
        phone?.let { body.put("phone", it) }
        avatar?.let { body.put("avatar_url", it) }
        authed("PATCH", "/users/me", body)
    }

    /** POST /uploads: server tải lên R2, trả URL công khai để gửi vào avatar_url / image_urls */
    suspend fun upload(jpeg: ByteArray): String = (authed("POST", "/uploads", image = jpeg) as JSONObject).getString("url")

    /** POST /devices/join: quét QR chia sẻ camera ESP32 của người khác, trả tên camera */
    suspend fun joinDevice(qr: String): String =
        (authed("POST", "/devices/join", JSONObject().put("code", qr)) as JSONObject).getString("name")

    /** GET /devices: camera mình sở hữu + được chia sẻ; lan_ip do ESP32 báo qua heartbeat (null nếu chưa báo) */
    suspend fun devices(): List<Device> = (authed("GET", "/devices") as JSONArray).objects().map { parseDevice(it) }

    /** GET /devices/:id: người ngoài nhận 404 */
    suspend fun device(id: Long): Device = parseDevice(authed("GET", "/devices/$id") as JSONObject)

    private fun parseDevice(o: JSONObject) = Device(
        o.getLong("device_id"), o.getString("name"), o.getString("role"),
        if (o.isNull("lan_ip")) null else o.getString("lan_ip"),
        if (o.isNull("last_seen_at")) null else o.getString("last_seen_at"),
    )

    /** GET /scans: ảnh camera của mình + camera được chia sẻ (từ lúc tham gia), mới nhất trước */
    // ponytail: chỉ 50 ảnh mới nhất; cần xem cũ hơn thì phân trang như StorePager
    suspend fun scans(): List<ScanItem> = (authed("GET", "/scans?size=50") as JSONObject).getJSONArray("items").objects().map { parseScan(it) }

    /** POST /scans: ảnh trong máy, server lưu ảnh rồi gửi qua AI, trả scan kèm các món AI đoán (cao nhất trước) */
    suspend fun scanPhoto(jpeg: ByteArray): ScanItem = parseScan(authed("POST", "/scans", image = jpeg) as JSONObject)

    private fun parseScan(o: JSONObject) = ScanItem(
        o.getLong("scan_id"), o.getString("image_url"), o.getString("source") == "ESP32", o.getString("created_at"),
        o.getJSONArray("results").objects().map { ScanGuess(it.getLong("food_id"), it.getString("food_name"), it.getDouble("confidence")) },
        if (o.isNull("confirmed_food_id")) null else o.getLong("confirmed_food_id"),
        o.optBoolean("recognized"),
    )

    /** POST /scans/:id/confirm: chốt món đúng (chọn món khác nếu AI đoán sai), thành viên camera chia sẻ ai sửa sau thì ghi đè */
    suspend fun confirmScan(scanId: Long, foodId: Long) {
        authed("POST", "/scans/$scanId/confirm", JSONObject().put("food_id", foodId))
    }

    suspend fun deleteAccount() {
        authed("DELETE", "/users/me")
        Local.clearSession()
    }

    // ---------- dữ liệu công khai ----------

    suspend fun stores(q: String, page: Int, size: Int = 20): Page<Store> {
        val o = req("GET", "/stores?q=${URLEncoder.encode(q, "UTF-8")}&page=$page&size=$size") as JSONObject
        return Page(o.getJSONArray("items").objects().map(::parseStore), o.getInt("total"))
    }

    suspend fun store(id: Long): Store = parseStore(req("GET", "/stores/$id") as JSONObject)

    suspend fun menu(storeId: Long): List<MenuItem> = (req("GET", "/stores/$storeId/menu") as JSONArray).objects().map {
        MenuItem(
            it.getLong("food_id"), it.getString("food_name"), it.getString("size"),
            it.get("price").toString().toBigDecimal(), it.getBoolean("is_available"),
        )
    }

    /**
     * Admin: POST /admin/stores, quán hiện ngay (server kiểm tra lại quyền).
     * User: POST /store-suggestions, chờ admin duyệt nên trả null.
     */
    suspend fun createStore(name: String, address: String, phone: String?, place: Place, open: String, close: String, images: List<String>, admin: Boolean): Store? {
        val body = JSONObject().put("name", name).put("address", address)
            .put("latitude", place.lat).put("longitude", place.lng)
            .put("open_time", open).put("close_time", close)
            .put("image_urls", JSONArray(images))
        if (phone != null) body.put("phone", phone)
        if (!admin) {
            authed("POST", "/store-suggestions", body)
            return null
        }
        return parseStore(authed("POST", "/admin/stores", body) as JSONObject).also { FoodIndex.invalidate() }
    }

    private val foods = ConcurrentHashMap<Long, Food>()

    private fun parseFood(it: JSONObject): Food =
        Food(it.getLong("food_id"), it.getString("name"), it.str("description"), it.strings("images"), it.strings("sizes"))

    suspend fun food(id: Long): Food = foods[id] ?: parseFood(req("GET", "/foods/$id") as JSONObject).also { foods[id] = it }

    suspend fun foods(q: String, page: Int, size: Int = 30): Page<Food> {
        val o = req("GET", "/foods?q=${URLEncoder.encode(q, "UTF-8")}&page=$page&size=$size") as JSONObject
        val items = o.getJSONArray("items").objects().map(::parseFood)
        items.forEach { foods[it.id] = it }
        return Page(items, o.getInt("total"))
    }

    /** Đã đăng nhập thì gửi kèm token để server trả my_reaction của đánh giá và trả lời */
    suspend fun reviews(kind: String, id: Long, page: Int = 1): Page<Review> {
        val o = asViewer("/${kind}s/$id/reviews?page=$page&size=30") as JSONObject
        return Page(o.getJSONArray("items").objects().map(::parseReview), o.getInt("total"))
    }

    /** images: link từ POST /uploads, tối đa 5; gửi cả danh sách để thay ảnh cũ */
    suspend fun saveReview(kind: String, id: Long, score: Int, comment: String, images: List<String>, reviewId: String? = null) {
        authed(if (reviewId == null) "POST" else "PATCH", "/${kind}s/$id/reviews" + (reviewId?.let { "/$it" } ?: ""),
            JSONObject().put("score", score).put("comment", comment.trim()).put("image_urls", JSONArray(images)))
    }

    suspend fun deleteReview(kind: String, id: Long, reviewId: String) {
        authed("DELETE", "/${kind}s/$id/reviews/$reviewId")
    }

    private fun parseReview(o: JSONObject): Review {
        val author = o.optJSONObject("author")
        return Review(
            o.getString("review_id"), o.getString("user_id"), author?.getString("username"), author?.str("avatar_url"),
            o.getInt("score"), o.str("comment"), o.strings("images"), o.getString("created_at"),
            o.counts(), o.optInt("reaction_count"), o.str("my_reaction"), o.optJSONArray("replies")?.objects()?.map(::parseComment).orEmpty(),
        )
    }

    // ---------- bài đăng (chồng thẻ kiểu Tinder) ----------

    /** Đã đăng nhập thì gửi kèm token để server trả my_reaction */
    private suspend fun asViewer(path: String): Any? = if (Local.session != null) authed("GET", path) else req("GET", path)

    /** Mới nhất trước */
    suspend fun posts(page: Int, size: Int = 10): Page<Post> {
        val o = asViewer("/posts?page=$page&size=$size") as JSONObject
        return Page(o.getJSONArray("items").objects().map(::parsePost), o.getInt("total"))
    }

    suspend fun post(id: String): Post = parsePost(asViewer("/posts/$id") as JSONObject)

    /** images: 1-10 link từ POST /uploads, ảnh đầu là ảnh bìa của thẻ */
    suspend fun createPost(caption: String, images: List<String>): Post =
        parsePost(authed("POST", "/posts", JSONObject().put("caption", caption.trim()).put("image_urls", JSONArray(images))) as JSONObject)

    suspend fun deletePost(id: String) {
        authed("DELETE", "/posts/$id")
    }

    /** type: like, love, haha, wow, sad, angry; null là bỏ react. Trả bài với số react mới */
    suspend fun react(id: String, type: String?): Post {
        if (type != null) return parsePost(authed("PUT", "/posts/$id/reaction", JSONObject().put("type", type)) as JSONObject)
        authed("DELETE", "/posts/$id/reaction")
        return post(id)
    }

    /** Trang bình luận (mới nhất trước), mỗi bình luận kèm các trả lời (1 lớp, cũ trước) */
    suspend fun comments(postId: String, page: Int): Page<Comment> {
        val o = asViewer("/posts/$postId/comments?page=$page&size=30") as JSONObject
        return Page(o.getJSONArray("items").objects().map(::parseComment), o.getInt("total"))
    }

    /** Bình luận / trả lời: POST vào [path] (vd "/posts/1/comments", "<mục cha>/replies"); edit thì PUT [path] của mục cần sửa */
    suspend fun saveText(path: String, content: String, images: List<String>, edit: Boolean = false) {
        authed(if (edit) "PUT" else "POST", path, JSONObject().put("content", content.trim()).put("image_urls", JSONArray(images)))
    }

    /** Xoá bình luận (kèm các trả lời) hoặc 1 trả lời */
    suspend fun delete(path: String) {
        authed("DELETE", path)
    }

    /** React bình luận, trả lời hoặc đánh giá ở [path]; type: like, love, haha, wow, sad, angry, null là bỏ react */
    suspend fun reactAt(path: String, type: String?) {
        if (type == null) authed("DELETE", "$path/reaction") else authed("PUT", "$path/reaction", JSONObject().put("type", type))
    }

    private fun parsePost(o: JSONObject): Post {
        val author = o.optJSONObject("author")
        val counts = o.getJSONObject("reactions")
        return Post(
            o.getString("post_id"), o.getString("user_id"), author?.getString("username"), author?.str("avatar_url"),
            o.str("caption"), o.strings("images"), counts.keys().asSequence().associateWith(counts::getInt),
            o.getInt("reaction_count"), o.str("my_reaction"), o.getInt("comment_count"), o.getString("created_at"),
        )
    }

    private fun parseComment(o: JSONObject): Comment {
        val author = o.optJSONObject("author")
        return Comment(
            o.getString("comment_id"), o.getString("user_id"), author?.getString("username"), author?.str("avatar_url"),
            o.str("content"), o.strings("images"), o.getString("created_at"),
            o.counts(), o.optInt("reaction_count"), o.str("my_reaction"),
            o.optJSONArray("replies")?.objects()?.map(::parseComment).orEmpty(),
        )
    }

    suspend fun favorites(kind: String): List<Saved> {
        val rows = allPages { page ->
            val o = authed("GET", "/users/me/favorites/${kind}s?page=$page&size=30") as JSONObject
            Page(o.getJSONArray("items").objects(), o.getInt("total"))
        }
        val gate = Semaphore(6)
        return coroutineScope {
            rows.map { row -> async {
                gate.withPermit {
                    val id = row.getLong("${kind}_id")
                    try {
                        if (kind == "store") store(id).let { Saved(kind, id, it.name, it.images.firstOrNull(), it.address) }
                        else food(id).let { Saved(kind, id, it.name, it.images.firstOrNull(), null) }
                    } catch (e: ApiException) {
                        if (e.status == 404) null else throw e
                    }
                }
            } }.awaitAll().filterNotNull()
        }
    }

    suspend fun setFavorite(kind: String, id: Long, saved: Boolean) {
        authed(if (saved) "PUT" else "DELETE", "/users/me/favorites/${kind}s/$id")
    }

    suspend fun history(): List<SearchEntry> = allPages { page ->
        val o = authed("GET", "/users/me/search-history?page=$page&size=30") as JSONObject
        Page(o.getJSONArray("items").objects().map(::parseHistory), o.getInt("total"))
    }

    suspend fun saveKeyword(keyword: String, id: Long? = null): SearchEntry = parseHistory(
        authed(if (id == null) "POST" else "PATCH", "/users/me/search-history" + (id?.let { "/$it" } ?: ""),
            JSONObject().put("keyword", keyword)) as JSONObject)

    suspend fun deleteHistory(id: Long? = null) {
        authed("DELETE", "/users/me/search-history" + (id?.let { "/$it" } ?: ""))
    }

    private fun parseHistory(o: JSONObject) = SearchEntry(o.getLong("history_id"), o.getString("keyword"), o.getString("created_at"))

    @Volatile private var sizeNames: Map<String, String>? = null

    /** S/M/L -> Nhỏ/Vừa/Lớn; lỗi thì trả rỗng để màn hình hiện mã size */
    suspend fun sizes(): Map<String, String> = sizeNames ?: runCatching {
        (req("GET", "/sizes") as JSONArray).objects().associate { it.getString("code") to it.getString("name") }
    }.getOrDefault(emptyMap()).also { if (it.isNotEmpty()) sizeNames = it }

    private fun parseStore(o: JSONObject) = Store(
        id = o.getLong("store_id"),
        name = o.getString("name"),
        address = o.getString("address"),
        phone = o.str("phone"),
        images = o.strings("images"),
        lat = o.getDouble("latitude"),
        lng = o.getDouble("longitude"),
        openTime = o.getString("open_time"),
        closeTime = o.getString("close_time"),
        isOpen = o.getBoolean("is_open"),
        rating = o.optDouble("rating", 0.0),
        ratingCount = o.optInt("rating_count", 0),
    )
}

/** Lấy catalog từ GET /foods; không crawl menu trong trang chủ hoặc tìm kiếm. */
object FoodIndex {
    // is_open, giờ, tên, ảnh quán đổi theo thời điểm gọi API: chỉ giữ 1 phút để thẻ quán ở Khám phá / Món không bị cũ
    private val catalog = Expiring(60_000, SystemClock::elapsedRealtime) {
        coroutineScope {
            val stores = async { allPages { Api.stores("", it, 30) } }
            val foods = async { allPages { Api.foods("", it) } }
            Catalog(stores.await(), foods.await().map { FoodHit(it.id, it.name, emptyList(), offersLoaded = false) })
        }
    }

    val stale get() = catalog.stale

    fun invalidate() = catalog.invalidate()

    suspend fun get(refresh: Boolean = false): Catalog = catalog.get(refresh)

    /** Server chưa có GET /foods/:id/stores; lấy menu khi người dùng cần giá/quán bán. */
    suspend fun offers(id: Long): FoodHit? {
        val stores = get().stores
        val menus = menusWith(id, stores, Api::menu)
        if (menus.size < stores.size) invalidate() // có quán vừa bị xoá: lần sau tải lại danh sách quán
        return groupOffers(menus).firstOrNull()
    }
}

/** Giữ kết quả [load] tối đa [maxAgeMs] ([now] tính bằng ms); refresh hoặc invalidate() thì tải lại */
internal class Expiring<T : Any>(private val maxAgeMs: Long, private val now: () -> Long, private val load: suspend () -> T) {
    private val lock = Mutex()
    @Volatile private var value: T? = null
    @Volatile private var loadedAt = 0L

    val stale: Boolean get() = value == null || now() - loadedAt >= maxAgeMs

    fun invalidate() {
        value = null
    }

    suspend fun get(refresh: Boolean = false): T = lock.withLock {
        value?.takeIf { !refresh && now() - loadedAt < maxAgeMs } ?: load().also { value = it; loadedAt = now() }
    }
}

/** Menu món [foodId] ở từng quán; quán đã bị xoá (404) thì bỏ qua thay vì làm hỏng cả trang món */
internal suspend fun menusWith(foodId: Long, stores: List<Store>, menu: suspend (Long) -> List<MenuItem>): List<Pair<Store, List<MenuItem>>> {
    val gate = Semaphore(6)
    return coroutineScope {
        stores.map { s ->
            async {
                gate.withPermit {
                    try {
                        s to menu(s.id).filter { it.foodId == foodId }
                    } catch (e: ApiException) {
                        if (e.status == 404) null else throw e
                    }
                }
            }
        }.awaitAll().filterNotNull()
    }
}

internal suspend fun <T> allPages(fetch: suspend (Int) -> Page<T>): List<T> {
    val items = mutableListOf<T>()
    var page = 1
    while (true) {
        val result = fetch(page++)
        items += result.items
        if (result.items.isEmpty() || items.size >= result.total) return items
    }
}

private fun JSONObject.str(key: String): String? = if (isNull(key)) null else getString(key)

/** "reactions": {"love": 3} -> số lượt theo loại; thiếu thì rỗng */
private fun JSONObject.counts(): Map<String, Int> =
    optJSONObject("reactions")?.let { c -> c.keys().asSequence().associateWith(c::getInt) }.orEmpty()

private fun JSONObject.strings(key: String): List<String> =
    optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
