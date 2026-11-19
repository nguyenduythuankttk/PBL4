package com.pbl4.food.v2.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lỗi gọi API. [status] = mã HTTP (0 = không tới được máy chủ); [raw] = nguyên văn field "error" server trả về
 * (tiếng Anh, KHÔNG đổi: app dịch bằng cách so khớp nguyên chuỗi, xem ErrorMessages.kt).
 */
class ApiException(val status: Int, val raw: String) : Exception("HTTP $status: $raw")

/**
 * Gọi REST backend Go ở `[baseUrl]/api/v1` bằng HttpURLConnection + org.json có sẵn trong Android
 * (không thêm thư viện, giống app cũ). Chạy trên Dispatchers.IO.
 */
class HttpClient(private val baseUrl: String) {

    suspend fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): Any? =
        withContext(Dispatchers.IO) {
            val conn = URL("$baseUrl/api/v1$path").openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 8_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("Accept-Language", AppLanguage.requestCode()) // món, kết quả quét theo ngôn ngữ app (A7)
                if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val text = (if (code < 400) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code >= 400) {
                    val raw = runCatching { JSONObject(text).optString("error") }.getOrDefault("")
                    throw ApiException(code, raw)
                }
                if (text.isBlank()) null else JSONTokener(text).nextValue()
            } catch (e: IOException) {
                throw ApiException(0, NETWORK)
            } finally {
                conn.disconnect()
            }
        }

    companion object {
        /** raw của lỗi không tới được máy chủ (mất WiFi, sai API_URL, server tắt) */
        const val NETWORK = "network"
    }
}
