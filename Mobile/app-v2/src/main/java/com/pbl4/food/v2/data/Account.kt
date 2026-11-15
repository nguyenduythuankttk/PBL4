package com.pbl4.food.v2.data

import android.content.Context
import org.json.JSONObject

/** Hồ sơ của tôi (GET /users/me). */
data class Me(
    val id: String,
    val username: String,
    val email: String,
    val emailVerified: Boolean,
    val avatarUrl: String?,
    /** Dạng E.164 (+84...), null = chưa có */
    val phone: String? = null,
)

internal fun parseMe(o: JSONObject, id: String) = Me(
    id = id,
    username = o.optString("username"),
    email = o.optString("email"),
    emailVerified = o.optBoolean("email_verified", true),
    avatarUrl = o.stringOrNull("avatar_url")?.takeIf { it.isNotBlank() },
    phone = o.stringOrNull("phone")?.takeIf { it.isNotBlank() },
)

/**
 * Số điện thoại người dùng gõ -> E.164 cho server (PATCH /users/me: `phone` binding e164). Giống `toE164` của app cũ
 * (Mobile/app/.../Model.kt): giữ chữ số và dấu +; "0..." -> "+84...", "84..." -> "+84...".
 */
fun toE164(phone: String): String {
    val digits = phone.filter { it.isDigit() || it == '+' }
    return when {
        digits.startsWith("+") -> digits
        digits.startsWith("84") -> "+$digits"
        digits.startsWith("0") -> "+84" + digits.drop(1)
        else -> digits
    }
}

private val E164 = Regex("^\\+[1-9]\\d{7,14}$")

/** Đúng dạng E.164 server nhận (+ rồi 8–15 chữ số, không bắt đầu bằng 0). */
fun isE164(phone: String): Boolean = E164.matches(phone)

/** "+84901234567" -> "0901234567" để hiện trong ô nhập (số nước khác giữ nguyên). */
fun phoneForInput(e164: String?): String = when {
    e164 == null -> ""
    e164.startsWith("+84") -> "0" + e164.drop(3)
    else -> e164
}

/** Tài khoản đang đăng nhập: hồ sơ, đổi email qua OTP (Trang 19). Chưa có API đổi mật khẩu (Cần backend). */
class AccountRepository(private val auth: AuthRepository) {
    suspend fun me(): Me = parseMe(auth.authed("GET", "/users/me") as JSONObject, auth.currentUserId().orEmpty())

    /** Gửi mã 6 số tới email MỚI (POST /users/me/email/otp). */
    suspend fun sendEmailOtp(newEmail: String) {
        auth.authed("POST", "/users/me/email/otp", JSONObject().put("email", newEmail.trim()))
    }

    /**
     * Sửa hồ sơ (PATCH /users/me): chỉ gửi trường có thay đổi. [username] 3–255 ký tự; [phoneE164] dạng E.164.
     * Server KHÔNG xoá được số điện thoại (bỏ trống = không đổi). Số đã có người dùng -> 409 "phone already in use".
     */
    suspend fun updateProfile(username: String?, phoneE164: String?): Me {
        val body = JSONObject()
        username?.let { body.put("username", it.trim()) }
        phoneE164?.let { body.put("phone", it) }
        return parseMe(auth.authed("PATCH", "/users/me", body) as JSONObject, auth.currentUserId().orEmpty())
    }

    /** Đổi ảnh đại diện (PUT /users/me/avatar, multipart trường "image", ≤ 5MB) -> hồ sơ mới. */
    suspend fun uploadAvatar(jpeg: ByteArray): Me =
        parseMe(auth.authedUpload("PUT", "/users/me/avatar", jpeg), auth.currentUserId().orEmpty())

    /** Xoá tài khoản (DELETE /users/me, 204) rồi xoá phiên trên máy (không gọi /auth/logout: tài khoản đã mất). */
    suspend fun deleteAccount() {
        auth.authed("DELETE", "/users/me")
        auth.forgetSession()
    }

    /** Đổi email bằng mã vừa nhận (POST /users/me/email). */
    suspend fun changeEmail(newEmail: String, otp: String) {
        auth.authed("POST", "/users/me/email", JSONObject().put("email", newEmail.trim()).put("otp", otp))
    }
}

/**
 * Cài đặt lưu trên máy (không bí mật nên không mã hóa): đã qua Màn chào chưa (Trang 13 chỉ hiện lần đầu, người dùng
 * chốt 13/11).
 */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bump_settings", Context.MODE_PRIVATE)

    var welcomeDone: Boolean
        get() = prefs.getBoolean(KEY_WELCOME, false)
        set(value) = prefs.edit().putBoolean(KEY_WELCOME, value).apply()

    private companion object {
        const val KEY_WELCOME = "welcome_done"
    }
}
