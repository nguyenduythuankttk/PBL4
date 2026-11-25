package com.pbl4.food.v2.ui.common

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import com.pbl4.food.v2.ui.theme.BumpTheme

/** Bộ nhớ đệm ảnh trong RAM: tối đa 8 ảnh (ảnh scan ESP32 nhỏ, đổi chậm). */
private object ImageCache : LruCache<String, ImageBitmap>(8)

/**
 * Ảnh tải từ link (ảnh scan trên R2 hoặc thư mục /uploads của server). Không thêm thư viện tải ảnh:
 * tải bằng HttpURLConnection, thu nhỏ còn cạnh dài ≤ 1080px rồi giải mã. Lỗi / đang tải: nền chàm.
 */
@Composable
fun RemoteImage(url: String, contentDescription: String?, modifier: Modifier = Modifier, placeholder: (@Composable () -> Unit)? = null) {
    var bitmap by remember(url) { mutableStateOf(ImageCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) { runCatching { download(url) }.getOrNull() }
            bitmap?.let { ImageCache.put(url, it) }
        }
    }
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription, modifier, contentScale = ContentScale.Crop)
    } else if (placeholder != null) {
        placeholder()
    } else {
        Box(modifier.background(BumpTheme.colors.indigo))
    }
}

private fun download(url: String): ImageBitmap? {
    val conn = URL(url).openConnection() as HttpURLConnection
    val bytes = try {
        conn.connectTimeout = 8_000
        conn.readTimeout = 15_000
        if (conn.responseCode >= 400) return null
        conn.inputStream.use { it.readBytes() }
    } finally {
        conn.disconnect()
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1080) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}
