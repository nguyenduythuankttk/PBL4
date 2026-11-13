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
)

internal fun parseMe(o: JSONObject, id: String) = Me(
    id = id,
    username = o.optString("username"),
    email = o.optString("email"),
    emailVerified = o.optBoolean("email_verified", true),
    avatarUrl = o.stringOrNull("avatar_url")?.takeIf { it.isNotBlank() },
)

/** Tài khoản đang đăng nhập: hồ sơ, đổi email qua OTP (Trang 19). Chưa có API đổi mật khẩu (Cần backend). */
class AccountRepository(private val auth: AuthRepository) {
    suspend fun me(): Me = parseMe(auth.authed("GET", "/users/me") as JSONObject, auth.currentUserId().orEmpty())

    /** Gửi mã 6 số tới email MỚI (POST /users/me/email/otp). */
    suspend fun sendEmailOtp(newEmail: String) {
        auth.authed("POST", "/users/me/email/otp", JSONObject().put("email", newEmail.trim()))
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
