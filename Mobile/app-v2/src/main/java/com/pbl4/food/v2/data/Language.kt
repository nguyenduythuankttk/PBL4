package com.pbl4.food.v2.data

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.LocaleList
import android.provider.Settings

/**
 * Ngôn ngữ riêng của app (spec 1.10), KHÔNG thêm thư viện (người dùng chốt 13/11):
 * Android 13+ đổi ngay trong app bằng LocaleManager (app tự vẽ lại); máy cũ hơn mở Cài đặt ngôn ngữ của hệ thống.
 * [code]: "vi" | "en" | "ja".
 */
object AppLanguage {
    val supported = listOf("vi", "en", "ja")

    /** Ngôn ngữ app đang dùng: chọn riêng cho app (Android 13+) hoặc ngôn ngữ máy; ngoài 3 thứ tiếng thì "vi". */
    fun current(context: Context): String {
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales?.takeIf { !it.isEmpty }?.get(0)?.language
        } else {
            null
        } ?: context.resources.configuration.locales.get(0)?.language
        return tag?.takeIf { it in supported } ?: "vi"
    }

    /** Đổi ngôn ngữ. Trả false nếu máy không đổi được trong app (đã mở Cài đặt hệ thống thay vào đó). */
    fun set(context: Context, code: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(code)
            return true
        }
        runCatching { context.startActivity(Intent(Settings.ACTION_LOCALE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return false
    }
}
