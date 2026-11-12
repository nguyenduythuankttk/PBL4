package com.pbl4.food

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Luồng MJPEG (:81/stream của firmware, /video của demo_web.py): mỗi khung = boundary + header + đúng Content-Length byte JPEG */
class MjpegReaderTest {
    private val boundary = "123456789000000000000987654321" // PART_BOUNDARY trong app_httpd.cpp

    private fun part(jpeg: ByteArray, lengthHeader: String? = "Content-Length") = ByteArrayOutputStream().apply {
        write("\r\n--$boundary\r\n".toByteArray())
        write("Content-Type: image/jpeg\r\n".toByteArray())
        if (lengthHeader != null) write("$lengthHeader: ${jpeg.size}\r\n".toByteArray())
        write("X-Timestamp: 12.000345\r\n\r\n".toByteArray())
        write(jpeg)
    }.toByteArray()

    // JPEG thật có thể chứa \r\n và cả chuỗi giống boundary: phải đọc theo Content-Length, không dò ký tự
    private val first = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 13, 10, 13, 10, 45, 45, 0xFF.toByte(), 0xD9.toByte())
    private val second = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun readsConsecutiveFramesByContentLength() {
        val reader = MjpegReader(ByteArrayInputStream(part(first) + part(second)))
        assertArrayEquals(first, reader.nextFrame())
        assertArrayEquals(second, reader.nextFrame())
        assertNull(reader.nextFrame())
    }

    // /video của demo_web.py (app xem qua AI): boundary "--frame" đứng đầu khung, "\r\n" sau JPEG
    @Test
    fun readsAiRelayFrames() {
        fun relay(jpeg: ByteArray) =
            "--frame\r\nContent-Type: image/jpeg\r\nContent-Length: ${jpeg.size}\r\n\r\n".toByteArray() + jpeg + "\r\n".toByteArray()
        val reader = MjpegReader(ByteArrayInputStream(relay(first) + relay(second)))
        assertArrayEquals(first, reader.nextFrame())
        assertArrayEquals(second, reader.nextFrame())
        assertNull(reader.nextFrame())
    }

    @Test
    fun headerNameIsCaseInsensitive() {
        val reader = MjpegReader(ByteArrayInputStream(part(second, lengthHeader = "content-length")))
        assertArrayEquals(second, reader.nextFrame())
    }

    @Test
    fun truncatedFrameReturnsNull() {
        val whole = part(first)
        val reader = MjpegReader(ByteArrayInputStream(whole.copyOf(whole.size - 3)))
        assertNull(reader.nextFrame())
    }

    @Test
    fun frameWithoutContentLengthReturnsNullInsteadOfHanging() {
        val reader = MjpegReader(ByteArrayInputStream(part(first, lengthHeader = null)))
        assertNull(reader.nextFrame())
    }
}
