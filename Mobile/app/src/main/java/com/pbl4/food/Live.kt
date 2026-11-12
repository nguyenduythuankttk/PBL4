package com.pbl4.food

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** AI đọc camera (python demo_web.py): mặc định cùng máy với backend, cổng 8002 (xem app/build.gradle.kts) */
private const val AI = BuildConfig.AI_URL

/**
 * Video trực tiếp + trạng thái chốt món, giống trang "Camera nhận diện" của web. ESP32-CAM chỉ phát video cho 1 bên
 * và bên đó là AI: demo_web.py đọc thẳng :81/stream, chốt món sau 6 khung liền rồi gửi lên server.
 * App không mở thẳng camera, chỉ xem bản phát lại /video của AI (nhiều người xem cùng lúc được) và hỏi /api/result.
 * Chỉ giữ kết nối khi màn hình đang hiện.
 */
// ponytail: 1 AI_URL cho mọi camera (lúc demo chỉ có 1); nhiều camera thì cho AI báo địa chỉ lên Go theo device key như heartbeat
@Composable
fun LiveCameraScreen(nav: Nav, deviceId: Long) {
    val data = rememberLoader(deviceId to Local.sessionGeneration) { Api.device(deviceId) }
    val device = (data.state as? Load.Ok)?.data
    Scaffold(topBar = { BackBar(device?.name ?: "Camera trực tiếp", nav::back) }) { pad ->
        when (val s = data.state) {
            Load.Loading -> Loading(Modifier.fillMaxSize().padding(pad))
            is Load.Err -> ErrorState(s.message, Modifier.padding(pad)) { data.load() }
            is Load.Ok -> LiveCamera(nav, s.data.lanIp, Modifier.padding(pad))
        }
    }
}

/** Phần app hiện của GET /api/result (demo_web.py) */
private data class AiResult(
    val status: String, // waiting · lost · none · confirming · confirmed
    val dish: String?, // confirming: món của khung hiện tại; confirmed: món đã chốt
    val confidence: Double,
    val streak: Int,
    val frames: Int, // số lần đoán liên tiếp cần để chốt (6)
    val time: String?, // giờ chốt
)

private fun parseResult(o: JSONObject): AiResult {
    val status = o.getString("status")
    val confirmed = o.optJSONObject("confirmed")
    val shown = when (status) {
        "confirmed" -> confirmed
        "confirming" -> o.optJSONObject("current")
        else -> null
    }
    return AiResult(
        status, shown?.getString("name"), shown?.getDouble("confidence") ?: 0.0,
        o.getInt("streak"), o.getInt("confirm_frames"), confirmed?.getString("time"),
    )
}

@Composable
private fun LiveCamera(nav: Nav, cameraIp: String?, modifier: Modifier) {
    val context = LocalContext.current
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var result by remember { mutableStateOf<AiResult?>(null) }
    var aiDown by remember { mutableStateOf(false) }

    // Android 17+ (target SDK 37) phải có quyền mạng cục bộ mới gọi được IP trong LAN
    fun hasLocalNetwork() = Build.VERSION.SDK_INT < 37 || !isLocalNetworkUrl(AI) ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(hasLocalNetwork()) }
    val askLocalNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) { if (!allowed) askLocalNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(allowed) {
        if (!allowed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                while (true) {
                    try {
                        readStream("$AI/video") { frame = it }
                    } catch (e: IOException) {
                        // AI tắt / mất mạng: vòng hỏi /api/result bên dưới báo cho người dùng, ở đây chỉ nối lại
                    }
                    delay(2_000)
                }
            }
            while (true) {
                result = try {
                    fetchResult()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                aiDown = result == null
                delay(500)
            }
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = gutter).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(16.dp)).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            frame?.let {
                Image(it, "Video trực tiếp từ camera", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                // model chỉ nhìn ô vuông giữa khung (cạnh ngắn resize 256 rồi cắt 224 = 87,5%), giống khung nét đứt trên web
                Box(Modifier.fillMaxHeight(0.875f).aspectRatio(1f).border(2.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(8.dp)))
            }
            val problem = when {
                !allowed -> "Cần quyền truy cập mạng cục bộ để xem video từ máy chạy AI."
                aiDown -> "Chưa kết nối được AI nhận diện ($AI).\nTrên máy chạy AI: python demo_web.py " +
                    "--source http://${cameraIp ?: "<IP camera>"}:81/stream --host 0.0.0.0"
                else -> null
            }
            when {
                problem != null -> Text(
                    problem,
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.7f)).padding(16.dp),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
                frame == null -> CircularProgressIndicator(Modifier.size(32.dp), color = Color.White, strokeWidth = 3.dp)
            }
        }
        result?.let { AiStatus(it) }
        Text(
            "Đặt món vào trong khung vuông, AI tự chốt món sau 6 khung hình liên tiếp. Kết quả lưu ở Camera nhận diện, " +
                "bấm Đúng hoặc chọn món khác để giúp đo độ chính xác của AI.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(onClick = nav::back, modifier = Modifier.fillMaxWidth()) { Text("Xem kết quả") }
    }
}

/** Nhãn trạng thái, món đang xét / đã chốt, độ tin cậy và các chấm đếm khung liên tiếp, giống trang web */
@Composable
private fun AiStatus(r: AiResult) {
    val c = MaterialTheme.colorScheme
    val done = r.status == "confirmed"
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (r.status) {
                    "waiting" -> "Đang chờ hình từ camera"
                    "lost" -> "Mất tín hiệu camera"
                    "confirming" -> "Đang xác nhận ${r.streak}/${r.frames}"
                    "confirmed" -> "Đã chốt món lúc ${r.time}"
                    else -> "Chưa nhận diện được"
                },
                style = MaterialTheme.typography.labelLarge,
                color = when (r.status) {
                    "confirmed" -> c.primary
                    "lost" -> c.error
                    else -> c.onSurfaceVariant
                },
            )
            Text(
                r.dish ?: if (r.status == "none") "Không phải món ăn / chưa rõ" else "—",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (done) c.onSurface else c.onSurfaceVariant,
            )
            if (r.dish != null) {
                Text("Độ tin cậy ${(r.confidence * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = { r.confidence.toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = c.primary,
                    trackColor = c.surfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(r.frames) { i ->
                    Box(Modifier.size(12.dp).clip(CircleShape).background(if (done || i < r.streak) c.primary else c.surfaceVariant))
                }
            }
        }
    }
}

/** GET /api/result của demo_web.py */
private suspend fun fetchResult(): AiResult = withContext(Dispatchers.IO) {
    val conn = URL("$AI/api/result").openConnection() as HttpURLConnection
    conn.connectTimeout = 3_000
    conn.readTimeout = 3_000
    try {
        parseResult(JSONObject(conn.inputStream.bufferedReader().use { it.readText() }))
    } finally {
        conn.disconnect()
    }
}

/**
 * Đọc MJPEG tới khi luồng kết thúc (trả về bình thường) hoặc lỗi mạng (IOException).
 * Huỷ coroutine thì đóng kết nối ngay.
 */
private suspend fun readStream(url: String, onFrame: (ImageBitmap) -> Unit) = coroutineScope {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 3_000
    conn.readTimeout = 10_000 // AI mất hình từ camera thì không gửi khung nào: hết giờ rồi nối lại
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
            val reader = MjpegReader(conn.inputStream)
            while (true) {
                val jpeg = reader.nextFrame() ?: break
                BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.let { onFrame(it.asImageBitmap()) }
            }
        }
    } finally {
        closer.cancel()
    }
}
