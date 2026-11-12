package com.pbl4.food.v2.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Đăng nhập email + mật khẩu (POST /auth/login), lưu token mã hóa, tự gia hạn (POST /auth/refresh) khi gặp 401.
 * Refresh token chỉ dùng được 1 lần nên mọi lần gia hạn đi qua [mutex]; request khác vừa gia hạn xong thì dùng luôn.
 * [session] = null nghĩa là chưa đăng nhập: giao diện quay về màn đăng nhập.
 */
class AuthRepository(private val http: HttpClient, private val store: TokenStore) {
    private val tokens = MutableStateFlow(store.load())
    val session: StateFlow<Tokens?> = tokens.asStateFlow()
    private val mutex = Mutex()

    suspend fun login(email: String, password: String) {
        val res = http.call("POST", "/auth/login", JSONObject().put("email", email.trim()).put("password", password))
        save(res as JSONObject)
    }

    /** Đăng xuất ở máy trước, thu hồi refresh token ở server sau (lỗi mạng thì bỏ qua). */
    suspend fun logout() {
        val old = tokens.value
        clear()
        if (old != null) runCatching { http.call("POST", "/auth/logout", JSONObject().put("refresh_token", old.refresh)) }
    }

    /** Gọi API cần đăng nhập; 401 thì gia hạn 1 lần rồi thử lại. */
    suspend fun authed(method: String, path: String, body: JSONObject? = null): Any? {
        val used = tokens.value ?: throw ApiException(401, ErrorMessages.SESSION_EXPIRED)
        try {
            return http.call(method, path, body, used.access)
        } catch (e: ApiException) {
            if (e.status != 401) throw e
        }
        val fresh = mutex.withLock {
            val now = tokens.value ?: throw ApiException(401, ErrorMessages.SESSION_EXPIRED)
            if (now.access != used.access) return@withLock now // request khác vừa gia hạn
            try {
                save(http.call("POST", "/auth/refresh", JSONObject().put("refresh_token", now.refresh)) as JSONObject)
            } catch (e: ApiException) {
                if (e.status == 400 || e.status == 401) {
                    clear()
                    throw ApiException(401, ErrorMessages.SESSION_EXPIRED)
                }
                throw e
            }
        }
        return http.call(method, path, body, fresh.access)
    }

    private fun save(o: JSONObject): Tokens {
        val t = Tokens(o.getString("access_token"), o.getString("refresh_token"))
        store.save(t)
        tokens.value = t
        return t
    }

    private fun clear() {
        store.clear()
        tokens.value = null
    }
}
