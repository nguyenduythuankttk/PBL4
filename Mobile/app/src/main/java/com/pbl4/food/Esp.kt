package com.pbl4.food

import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Camera ESP32. App không mở thẳng camera (ESP chỉ phát video cho 1 bên, bên đó là AI demo_web.py):
 * video và kết quả nhận diện xem qua AI ở Live.kt.
 */
object Esp {
    /** Camera coi là đang bật khi gửi heartbeat trong 3 phút gần đây (ESP gửi mỗi 60 giây) */
    fun isOnline(lastSeenAt: String?, now: Long = System.currentTimeMillis()): Boolean = lastSeenAt != null && runCatching {
        val at = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(lastSeenAt.replace(Regex("""\.\d+"""), ""))!!.time
        now - at < 3 * 60_000
    }.getOrDefault(false)
}

/**
 * Đọc luồng multipart/x-mixed-replace (/video của demo_web.py, cùng dạng :81/stream của firmware): mỗi khung là
 * dòng "--<boundary>" + các dòng header + dòng trống + đúng Content-Length byte JPEG.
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
