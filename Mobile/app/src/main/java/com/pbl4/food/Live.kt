package com.pbl4.food

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** Lỗi khi xem video: message hiện cho người dùng */
private class StreamProblem(message: String) : Exception(message)

/**
 * Video trực tiếp từ ESP32-CAM (http://<lan_ip>:81/stream) và nút Chụp (http://<lan_ip>/scan), điện thoại phải cùng WiFi với camera.
 * ESP chỉ phát video cho 1 bên mỗi lúc, nên chỉ giữ kết nối khi màn hình đang hiện; rời màn là đóng ngay.
 */
@Composable
fun LiveCameraScreen(nav: Nav, deviceId: Long) {
    val data = rememberLoader(deviceId to Local.sessionGeneration) { Api.device(deviceId) }
    val device = (data.state as? Load.Ok)?.data
    Scaffold(topBar = { BackBar(device?.name ?: "Camera trực tiếp", nav::back) }) { pad ->
        when (val s = data.state) {
            Load.Loading -> Loading(Modifier.fillMaxSize().padding(pad))
            is Load.Err -> ErrorState(s.message, Modifier.padding(pad)) { data.load() }
            is Load.Ok -> {
                val ip = s.data.lanIp
                if (ip == null) {
                    ErrorState("Camera chưa báo địa chỉ. Kiểm tra camera đã bật và đã nạp key.", Modifier.padding(pad)) { data.load() }
                } else {
                    LiveCamera(nav, ip, Modifier.padding(pad))
                }
            }
        }
    }
}

@Composable
private fun LiveCamera(nav: Nav, ip: String, modifier: Modifier) {
    val context = LocalContext.current
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) } // tăng để kết nối lại
    var capturing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Android 17+ (target SDK 37) phải có quyền mạng cục bộ mới gọi được IP trong LAN
    fun hasLocalNetwork() = Build.VERSION.SDK_INT < 37 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(hasLocalNetwork()) }
    val askLocalNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (!it) problem = "Cần quyền truy cập mạng cục bộ để xem camera trong WiFi."
    }
    LaunchedEffect(Unit) { if (!allowed) askLocalNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ip, attempt, allowed) {
        if (!allowed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            problem = null
            try {
                readStream(ip) { frame = it }
                problem = "Mất kết nối với camera."
            } catch (e: CancellationException) {
                throw e
            } catch (e: StreamProblem) {
                problem = e.message
            }
        }
    }

    fun capture() {
        if (capturing) return
        capturing = true
        scope.launch {
            try {
                val top = Esp.capture(ip).results.firstOrNull()
                // giống luồng "Tải ảnh lên": AI chắc từ 50% thì mở trang món, chưa chắc thì về danh sách để chọn món đúng
                when {
                    top == null -> {
                        Local.notify("Không nhận ra món nào, chọn món đúng giúp mình nhé.")
                        nav.back()
                    }
                    top.confidence < 0.5 -> {
                        Local.notify("AI chưa chắc lắm (${(top.confidence * 100).toInt()}%), xem gợi ý rồi chọn món đúng nhé.")
                        nav.back()
                    }
                    else -> {
                        Local.notify("Nhận ra ${top.foodName} (${(top.confidence * 100).toInt()}%), đây là các quán đang bán.")
                        nav.go("food/${top.foodId}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Local.notify(errorText(e))
            } finally {
                capturing = false
            }
        }
    }

    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().padding(horizontal = gutter), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(16.dp)).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            frame?.let { Image(it, "Video trực tiếp từ camera", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            val message = problem
            when {
                message != null -> Column(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.7f)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(message, color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    if (allowed) OutlinedButton(onClick = { attempt++ }, Modifier.padding(top = 12.dp)) { Text("Kết nối lại", color = Color.White) }
                }
                frame == null -> CircularProgressIndicator(Modifier.size(32.dp), color = Color.White, strokeWidth = 3.dp)
            }
        }
        Text(
            "Camera $ip · điện thoại cần cùng WiFi với camera",
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
        )
        Button(
            onClick = ::capture,
            enabled = !capturing && allowed,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            if (capturing) {
                CircularProgressIndicator(Modifier.size(20.dp), color = c.onPrimary, strokeWidth = 2.dp)
                Text("  Đang nhận diện…")
            } else {
                Icon(CameraIcon, null, Modifier.size(20.dp))
                Text("  Chụp và nhận diện")
            }
        }
    }
}

/**
 * Đọc MJPEG tới khi luồng kết thúc (trả về bình thường) hoặc lỗi (ném StreamProblem kèm câu cho người dùng).
 * Huỷ coroutine thì đóng kết nối ngay, để ESP nhả chỗ cho bên khác.
 */
private suspend fun readStream(ip: String, onFrame: (ImageBitmap) -> Unit) = coroutineScope {
    val conn = URL(Esp.streamUrl(ip)).openConnection() as HttpURLConnection
    conn.connectTimeout = 3_000
    conn.readTimeout = 5_000 // ESP đang phát cho bên khác: nhận kết nối nhưng không gửi gì
    // đọc socket không dừng khi bị huỷ coroutine, nên đóng kết nối từ một coroutine khác
    val closer = launch(Dispatchers.IO) {
        try {
            awaitCancellation()
        } finally {
            conn.disconnect()
        }
    }
    try {
        withContext(Dispatchers.IO) {
            try {
                conn.connect()
            } catch (e: IOException) {
                throw StreamProblem(Esp.notReachable(ip))
            }
            var frames = 0
            try {
                val reader = MjpegReader(conn.inputStream)
                while (true) {
                    val jpeg = reader.nextFrame() ?: break
                    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.let {
                        frames++
                        onFrame(it.asImageBitmap())
                    }
                }
            } catch (e: SocketTimeoutException) {
                throw StreamProblem(
                    if (frames == 0) "Camera đang được thiết bị khác xem (ví dụ AI live trên máy tính). Đóng bên đó rồi kết nối lại."
                    else "Camera không gửi hình nữa.",
                )
            } catch (e: IOException) {
                throw StreamProblem("Mất kết nối với camera.")
            }
        }
    } finally {
        closer.cancel()
    }
}
