package com.pbl4.food

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

data class Session(val access: String, val refresh: String) {
    private val claims: JSONObject? get() = runCatching {
        val payload = Base64.decode(access.split('.')[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        JSONObject(String(payload))
    }.getOrNull()
    /** Claims chỉ dùng hiển thị; quyền truy cập luôn do server kiểm tra. */
    val isAdmin: Boolean get() = claims?.optString("role") == "admin"
    val userId: String? get() = claims?.optString("sub")?.takeIf { it.isNotBlank() }
}

data class Saved(val kind: String, val id: Long, val name: String, val image: String?, val sub: String?, val at: Long = System.currentTimeMillis())

/** Guest lưu tại máy. Tài khoản dùng API; lịch sử đã xem vẫn lưu riêng theo user vì backend chỉ hỗ trợ từ khoá. */
object Local {
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sync = Mutex()
    var session by mutableStateOf<Session?>(null)
        private set
    var sessionGeneration by mutableStateOf(0L)
        private set
    var favorites by mutableStateOf(listOf<Saved>())
        private set
    var viewed by mutableStateOf(listOf<Saved>())
        private set
    var keywords by mutableStateOf(listOf<String>())
        private set
    var history by mutableStateOf(listOf<SearchEntry>())
        private set
    var busy by mutableStateOf(false)
        private set
    var syncError by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var myPlace by mutableStateOf<Place?>(null)
        private set
    /** myPlace lấy từ GPS (không phải điểm chọn tay trên bản đồ) */
    var myPlaceFromGps by mutableStateOf(false)
        private set
    /** Tự cập nhật myPlace theo GPS; chọn điểm khác trên bản đồ thì tắt tới lần mở app sau (không lưu xuống máy) */
    var followGps by mutableStateOf(true)
        private set
    /** Các ô lưới ~150 m người dùng đã đi qua, lưu riêng theo khách / tài khoản */
    var exploredCells by mutableStateOf<Set<GridCell>>(emptySet())
        private set
    /** Bật/tắt ghi nhận những nơi đã đến trên bản đồ */
    var exploreEnabled by mutableStateOf(false)
        private set
    /** Đã bấm "Để sau" hoặc "Bật" ở thẻ mời bật vị trí trên Bản đồ */
    var exploreDismissed by mutableStateOf(false)
        private set
    /** Đã tự hỏi quyền vị trí lúc mở app; chỉ hỏi 1 lần, sau đó người dùng cấp qua "Vị trí của tôi" */
    val locationAsked get() = prefs.getBoolean("location_asked", false)
    fun markLocationAsked() = prefs.edit().putBoolean("location_asked", true).apply()
    private val owner get() = session?.userId ?: "guest"
    private fun key(name: String) = "$owner:$name"

    fun init(context: Context) {
        prefs = context.getSharedPreferences("pbl4", Context.MODE_PRIVATE)
        session = prefs.getString("access", null)?.let { a -> prefs.getString("refresh", null)?.let { Session(a, it) } }
        // Legacy local data belongs to guest; never silently upload or attach it to a signed-in user.
        if (!prefs.getBoolean("isolated_storage", false)) {
            prefs.edit().apply {
                listOf("favorites", "viewed", "keywords").forEach { name -> prefs.getString(name, null)?.let { putString("guest:$name", it) }; remove(name) }
                putBoolean("isolated_storage", true)
            }.apply()
        }
        restoreOwner()
        myPlace = prefs.getString("place", null)?.let { s -> runCatching {
            JSONObject(s).let { Place(it.getDouble("lat"), it.getDouble("lng"), it.optString("address").ifEmpty { null }) }
        }.getOrNull() }
        myPlaceFromGps = prefs.getString("place", null)?.let { runCatching { JSONObject(it).optBoolean("gps") }.getOrNull() } ?: false
    }

    private fun restoreOwner() {
        favorites = if (session == null) readSaved(key("favorites")) else emptyList()
        viewed = readSaved(key("viewed"))
        keywords = if (session == null) runCatching {
            JSONArray(prefs.getString(key("keywords"), "[]")).let { a -> List(a.length()) { a.getString(it) } }
        }.getOrDefault(emptyList()) else emptyList()
        exploredCells = decodeExploredCells(prefs.getString(key("explored"), null))
        exploreEnabled = prefs.getBoolean(key("explore_enabled"), false)
        exploreDismissed = prefs.getBoolean(key("explore_dismissed"), false)
        history = emptyList()
        busy = false
        syncError = null
        message = null
    }

    fun requireSession(generation: Long) {
        if (generation != sessionGeneration || session == null) throw ApiException(401, "Phiên đăng nhập đã thay đổi. Vui lòng thử lại.")
    }

    fun saveSession(s: Session) {
        val changed = session?.userId != s.userId || session == null
        session = s
        prefs.edit().putString("access", s.access).putString("refresh", s.refresh).apply()
        if (changed) { sessionGeneration++; restoreOwner() }
    }

    fun clearSession() {
        session = null
        sessionGeneration++
        prefs.edit().remove("access").remove("refresh").apply()
        restoreOwner()
    }

    fun saveOAuthVerifier(verifier: String) = prefs.edit().putString("oauth_verifier", verifier).apply()

    /** Trình duyệt quay về pbl4food://oauth?code=... hoặc ?error=... */
    fun finishOAuth(code: String?, error: String?) {
        val verifier = prefs.getString("oauth_verifier", null)
        prefs.edit().remove("oauth_verifier").apply()
        if (code == null || verifier == null) { message = oauthError(error); return }
        scope.launch {
            try {
                Api.oauthExchange(code, verifier)
                message = "Đăng nhập thành công."
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { message = errorText(e) }
        }
    }

    /** Mã lỗi từ Server/internal/auth/handler.go errorCode */
    private fun oauthError(code: String?) = when (code) {
        "access_denied" -> "Bạn đã huỷ đăng nhập."
        "email_missing" -> "Tài khoản này không cung cấp email, hãy dùng cách đăng nhập khác."
        "email_not_verified" -> "Email của tài khoản này chưa được xác minh."
        "email_taken" -> "Email này đã gắn với tài khoản khác. Đăng nhập bằng email và mật khẩu."
        "admin_oauth_disabled" -> "Tài khoản quản trị chỉ đăng nhập bằng email và mật khẩu."
        "unsupported_provider" -> "Máy chủ chưa bật cách đăng nhập này."
        "invalid_state", null -> "Phiên đăng nhập đã hết hạn, thử lại nhé."
        else -> "Đăng nhập thất bại, thử lại sau nhé."
    }

    fun dismissMessage() { message = null }
    fun notify(text: String) { message = text }

    private fun remote(action: suspend () -> Unit) {
        val generation = sessionGeneration
        scope.launch {
            sync.withLock {
                if (generation != sessionGeneration) return@withLock
                busy = true
                try {
                    requireSession(generation)
                    action()
                    syncError = null
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) {
                    if (generation == sessionGeneration) { syncError = errorText(e); message = errorText(e) }
                } finally { if (generation == sessionGeneration) busy = false }
            }
        }
    }

    fun refresh() {
        if (session == null) return
        remote {
            val generation = sessionGeneration
            val saved = Api.favorites("store") + Api.favorites("food")
            val searches = Api.history()
            requireSession(generation)
            favorites = saved
            history = searches
            keywords = searches.map { it.keyword }.distinct().take(10)
        }
    }

    /** fromGps = false: điểm chọn tay, ngừng tự cập nhật theo GPS tới lần mở app sau */
    fun saveMyPlace(p: Place, fromGps: Boolean) {
        myPlace = p
        myPlaceFromGps = fromGps
        followGps = fromGps
        prefs.edit().putString(
            "place", JSONObject().put("lat", p.lat).put("lng", p.lng).put("address", p.address ?: "").put("gps", fromGps).toString(),
        ).apply()
    }

    fun isFavorite(kind: String, id: Long) = favorites.any { it.kind == kind && it.id == id }

    fun toggleFavorite(item: Saved) {
        if (busy) return
        val save = !isFavorite(item.kind, item.id)
        fun apply() { favorites = if (save) listOf(item) + favorites.filterNot { it.same(item) } else favorites.filterNot { it.same(item) } }
        if (session == null) { apply(); writeSaved(key("favorites"), favorites) }
        else remote { Api.setFavorite(item.kind, item.id, save); apply() }
    }

    fun addViewed(item: Saved) {
        viewed = (listOf(item) + viewed.filterNot { it.same(item) }).take(50)
        writeSaved(key("viewed"), viewed)
    }

    fun addKeyword(keyword: String) {
        val k = keyword.trim()
        if (k.isEmpty()) return
        if (k.codePointCount(0, k.length) > 255) { message = "Từ khoá tối đa 255 ký tự."; return }
        if (session == null) {
            keywords = (listOf(k) + keywords.filterNot { it.equals(k, ignoreCase = true) }).take(10)
            prefs.edit().putString(key("keywords"), JSONArray(keywords).toString()).apply()
        } else remote {
            val row = Api.saveKeyword(k)
            // server đã xoá dòng cũ cùng từ khoá (MySQL so không phân biệt hoa thường, dấu): bỏ luôn ở đây cho khớp
            history = listOf(row) + history.filterNot { it.keyword.fold() == row.keyword.fold() }
            keywords = history.map { it.keyword }.distinct().take(10)
        }
    }

    fun editKeyword(id: Long, keyword: String, onDone: () -> Unit = {}) {
        remote {
            val row = Api.saveKeyword(keyword.trim(), id)
            history = history.map { if (it.id == id) row else it }
            keywords = history.map { it.keyword }.distinct().take(10)
            onDone()
        }
    }

    fun deleteKeyword(id: Long, onDone: () -> Unit = {}) {
        remote {
            Api.deleteHistory(id)
            history = history.filterNot { it.id == id }
            keywords = history.map { it.keyword }.distinct().take(10)
            onDone()
        }
    }

    fun clearKeywords() {
        if (session == null) { keywords = emptyList(); prefs.edit().remove(key("keywords")).apply() }
        else remote { Api.deleteHistory(); history = emptyList(); keywords = emptyList() }
    }

    fun clearHistory(onDone: () -> Unit = {}) {
        fun clearViewed() { viewed = emptyList(); prefs.edit().remove(key("viewed")).apply() }
        if (session == null) { clearKeywords(); clearViewed(); onDone() }
        else remote { Api.deleteHistory(); history = emptyList(); keywords = emptyList(); clearViewed(); onDone() }
    }

    fun setExplore(enabled: Boolean) {
        exploreEnabled = enabled
        prefs.edit().putBoolean(key("explore_enabled"), enabled).apply()
    }

    fun dismissExplorePrompt() {
        exploreDismissed = true
        prefs.edit().putBoolean(key("explore_dismissed"), true).apply()
    }

    // ponytail: giới hạn 20.000 ô (~450 km²) trong SharedPreferences; nếu cần hành trình dài hơn thì chuyển sang SQLite/Room với chỉ mục không gian hoặc nén quadtree
    fun recordExplored(lat: Double, lng: Double) {
        if (!exploreEnabled) return
        val cell = toGridCell(lat, lng)
        if (cell in exploredCells && exploredCells.size < MAX_EXPLORED_CELLS) return
        exploredCells = appendExploredCell(exploredCells, cell, MAX_EXPLORED_CELLS)
        prefs.edit().putString(key("explored"), encodeExploredCells(exploredCells)).apply()
    }

    fun clearExplored() {
        exploredCells = emptySet()
        prefs.edit().remove(key("explored")).apply()
    }

    private fun Saved.same(o: Saved) = kind == o.kind && id == o.id
    private fun readSaved(key: String): List<Saved> = runCatching {
        val a = JSONArray(prefs.getString(key, "[]"))
        List(a.length()) {
            val o = a.getJSONObject(it)
            Saved(o.getString("kind"), o.getLong("id"), o.getString("name"), o.optString("image").ifEmpty { null }, o.optString("sub").ifEmpty { null }, o.getLong("at"))
        }
    }.getOrDefault(emptyList())
    private fun writeSaved(key: String, items: List<Saved>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("kind", it.kind).put("id", it.id).put("name", it.name).put("image", it.image ?: "").put("sub", it.sub ?: "").put("at", it.at)) }
        prefs.edit().putString(key, a.toString()).apply()
    }
}
