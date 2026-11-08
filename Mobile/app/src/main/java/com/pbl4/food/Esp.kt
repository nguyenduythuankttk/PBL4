package com.pbl4.food

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Gọi thẳng ESP32-CAM trong cùng WiFi, không qua server (cách A trong
 * docs/superpowers/specs/2026-11-06-esp-live-camera-design.md). IP lấy từ lan_ip mà ESP báo qua heartbeat.
 */
object Esp {
    fun streamUrl(ip: String) = "http://$ip:81/stream"

    fun notReachable(ip: String) = "Điện thoại chưa cùng WiFi với camera ($ip). Vào WiFi của camera rồi thử lại."

    /** GET http://<ip>/scan: ESP chụp, gửi POST /devices/scans lên server, trả nguyên JSON server trả lời (hoặc {"error": ...}) */
    suspend fun capture(ip: String): ScanItem = withContext(Dispatchers.IO) {
        val conn = URL("http://$ip/scan").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 3_000
            conn.readTimeout = 40_000 // ESP chờ server + AI tối đa 35 giây
            try {
                conn.connect()
            } catch (e: IOException) {
                throw ApiException(0, notReachable(ip))
            }
            val text = try {
                (if (conn.responseCode < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (e: IOException) {
                throw ApiException(0, "Camera không trả lời kịp, thử chụp lại nhé.")
            }
            val o = runCatching { JSONObject(text) }.getOrNull() ?: throw ApiException(0, "Camera trả về dữ liệu lạ.")
            if (o.has("error")) throw ApiException(0, captureError(o.optString("error")))
            Api.parseScan(o)
        } finally {
            conn.disconnect()
        }
    }

    // lỗi từ firmware (uploadScan), từ HTTPClient của ESP khi không gọi được server, hoặc lỗi server trả về
    private val espHttpErrors = setOf(
        "connection refused", "send header failed", "send payload failed", "not connected", "connection lost",
        "no stream", "no HTTP server", "too less ram", "Transfer-Encoding not supported", "Stream write error", "read Timeout",
    )

    internal fun captureError(raw: String): String = when (raw) {
        "chua nhap deviceKey trong firmware" -> "Camera chưa nạp key, nhờ chủ camera nạp lại firmware."
        "chup anh loi" -> "Camera chụp lỗi, thử lại nhé."
        "invalid device key" -> "Key trong camera không đúng, nhờ chủ camera nạp lại firmware."
        in espHttpErrors -> "Camera không gửi được ảnh lên máy chủ ($raw). Kiểm tra serverUrl trong firmware."
        else -> Api.messageFor(raw) ?: "Camera báo lỗi: $raw"
    }

    /** Camera coi là đang bật khi gửi heartbeat trong 3 phút gần đây (ESP gửi mỗi 60 giây) */
    fun isOnline(lastSeenAt: String?, now: Long = System.currentTimeMillis()): Boolean = lastSeenAt != null && runCatching {
        val at = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(lastSeenAt.replace(Regex("""\.\d+"""), ""))!!.time
        now - at < 3 * 60_000
    }.getOrDefault(false)
}

/**
 * Đọc luồng multipart/x-mixed-replace của firmware (:81/stream): mỗi khung là
 * "\r\n--<boundary>\r\n" + các dòng header + dòng trống + đúng Content-Length byte JPEG.
 * Đọc theo Content-Length chứ không dò boundary, vì JPEG có thể chứa bất kỳ byte nào.
 */
class MjpegReader(input: InputStream) {
    private val input = input.buffered()

    /** Khung JPEG kế tiếp; null khi hết luồng, luồng bị cắt, hoặc khung không có Content-Length */
    fun nextFrame(): ByteArray? {
        var length = -1
        var inHeaders = false
        while (true) {
            val line = readLine() ?: return null
            when {
                line.isEmpty() -> if (inHeaders) break // dòng trống sau header: tới phần ảnh
                !inHeaders && line.startsWith("--") -> Unit // dòng boundary
                else -> {
                    inHeaders = true
                    val colon = line.indexOf(':')
                    if (colon > 0 && line.substring(0, colon).trim().equals("Content-Length", ignoreCase = true)) {
                        length = line.substring(colon + 1).trim().toIntOrNull() ?: -1
                    }
                }
            }
        }
        if (length !in 0..MAX_FRAME) return null
        val frame = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(frame, read, length - read)
            if (n < 0) return null
            read += n
        }
        return frame
    }

    /** Một dòng ASCII kết thúc bằng \n (bỏ \r); null khi hết luồng hoặc dòng dài bất thường (luồng hỏng) */
    private fun readLine(): String? {
        val line = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0 || line.length > 1024) return null
            if (b == '\n'.code) return line.toString().trimEnd('\r')
            line.append(b.toChar())
        }
    }

    private companion object {
        const val MAX_FRAME = 5 * 1024 * 1024 // ảnh UXGA lớn nhất của ESP32-CAM cũng dưới 1 MB
    }
}
