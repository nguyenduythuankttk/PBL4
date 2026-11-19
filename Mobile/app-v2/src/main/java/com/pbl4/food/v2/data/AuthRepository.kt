package com.pbl4.food.v2.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Đăng nhập email + mật khẩu (POST /auth/login), lưu token mã hóa, tự gia hạn (POST /auth/refresh) khi gặp 401.
 * Refresh token chỉ dùng được 1 lần nên mọi lần gia hạn đi qua [mutex]; request khác vừa gia hạn xong thì dùng luôn.
 * [session] = null nghĩa là chưa đăng nhập: giao diện quay về màn đăng nhập.
 */
/** Đọc "sub" từ phần giữa JWT (base64url). Sai định dạng trả null. */
internal fun jwtSubject(token: String): String? = runCatching {
    val payload = token.split(".")[1]
    // android.util.Base64 (java.util.Base64 cần API 26, app chạy từ API 24)
    val bytes = android.util.Base64.decode(payload, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)
    val json = String(bytes, Charsets.UTF_8)
    JSONObject(json).optString("sub").takeIf { it.isNotBlank() }
}.getOrNull()

class AuthRepository(private val http: HttpClient, private val store: TokenStore) {
    private val tokens = MutableStateFlow(store.load())
    val session: StateFlow<Tokens?> = tokens.asStateFlow()
    private val mutex = Mutex()

    suspend fun login(email: String, password: String) {
        val res = http.call("POST", "/auth/login", JSONObject().put("email", email.trim()).put("password", password))
        save(res as JSONObject)
    }

    /**
     * Đăng nhập Google (PKCE, server internal/auth/mobile.go): mở URL này trong trình duyệt; server đưa về
     * `pbl4food://oauth?code=…`, MainActivity gọi [finishOAuth]. Verifier lưu máy tới lúc đổi code.
     */
    fun oauthUrl(provider: String): String {
        val verifier = b64url(ByteArray(32).also(SecureRandom()::nextBytes))
        store.oauthVerifier = verifier
        val challenge = b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        return "${AppGraph.apiUrl}/api/v1/auth/oauth/$provider/login?app_challenge=$challenge"
    }

    /** Đổi code từ deep link + verifier lấy token (POST /auth/oauth/exchange), như đăng nhập thường. */
    suspend fun finishOAuth(code: String) {
        val verifier = store.oauthVerifier ?: throw ApiException(401, "invalid or expired code")
        store.oauthVerifier = null
        save(http.call("POST", "/auth/oauth/exchange", JSONObject().put("code", code).put("code_verifier", verifier)) as JSONObject)
    }

    private fun b64url(bytes: ByteArray): String =
        android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)

    /**
     * Mã người dùng đang đăng nhập: trường "sub" trong access token (JWT). GET /users/me không trả mã này mà
     * GET /posts chỉ có user_id, nên Hồ sơ cần nó để lọc "bài của tôi". Chỉ đọc, không kiểm chữ ký (server đã kiểm).
     */
    fun currentUserId(): String? = tokens.value?.access?.let { jwtSubject(it) }

    /** Đăng ký bước 1: gửi mã 6 số tới email (POST /auth/register/otp). Server chỉ cho xin lại sau 60 giây. */
    suspend fun sendRegisterOtp(email: String) {
        http.call("POST", "/auth/register/otp", JSONObject().put("email", email.trim()))
    }

    /** Đăng ký bước 2 (POST /auth/register): thành công thì server trả token, app vào thẳng như đã đăng nhập. */
    suspend fun register(username: String, email: String, password: String, otp: String) {
        val body = JSONObject()
            .put("username", username.trim())
            .put("email", email.trim())
            .put("password", password)
            .put("otp", otp)
        save(http.call("POST", "/auth/register", body) as JSONObject)
    }

    /** Đăng xuất ở máy trước, thu hồi refresh token ở server sau (lỗi mạng thì bỏ qua). */
    suspend fun logout() {
        val old = tokens.value
        clear()
        if (old != null) runCatching { http.call("POST", "/auth/logout", JSONObject().put("refresh_token", old.refresh)) }
    }

    /** Xoá phiên trên máy, KHÔNG gọi server (vd vừa xoá tài khoản: refresh token đã vô hiệu cùng tài khoản). */
    fun forgetSession() = clear()

    /**
     * Gửi 1 ảnh JPEG dạng multipart (trường "image", như app cũ và web) tới API cần đăng nhập: POST /uploads (trả {url}),
     * PUT /users/me/avatar (trả hồ sơ). 401 thì gọi nhẹ GET /users/me để [authed] tự gia hạn token rồi thử lại 1 lần.
     */
    suspend fun authedUpload(method: String, path: String, jpeg: ByteArray): JSONObject {
        val token = tokens.value?.access ?: throw ApiException(401, ErrorMessages.SESSION_EXPIRED)
        return try {
            multipartJpeg(method, path, jpeg, token)
        } catch (e: ApiException) {
            if (e.status != 401) throw e
            authed("GET", "/users/me")
            multipartJpeg(method, path, jpeg, tokens.value?.access ?: throw e)
        }
    }

    private suspend fun multipartJpeg(method: String, path: String, jpeg: ByteArray, token: String): JSONObject = withContext(Dispatchers.IO) {
        val boundary = "bump" + System.currentTimeMillis()
        val conn = URL("${AppGraph.apiUrl}/api/v1$path").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 8_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept-Language", AppLanguage.requestCode())
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"photo.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                out.write(jpeg)
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code >= 400) throw ApiException(code, runCatching { JSONObject(text).optString("error") }.getOrDefault(""))
            JSONObject(text)
        } catch (e: IOException) {
            throw ApiException(0, HttpClient.NETWORK)
        } finally {
            conn.disconnect()
        }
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
