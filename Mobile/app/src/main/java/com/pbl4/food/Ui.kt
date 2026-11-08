@file:OptIn(ExperimentalMaterial3Api::class)

package com.pbl4.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URL

// ================= theme =================
// Tông "lá dứa" giống web admin (Web/css/shared/style.css), vàng ấm cho sao đánh giá.

private val Light = lightColorScheme(
    primary = Color(0xFF2D6650), onPrimary = Color(0xFFFBFDFB),
    primaryContainer = Color(0xFFE2EDE6), onPrimaryContainer = Color(0xFF21533F),
    secondary = Color(0xFF4D6357), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2EDE6), onSecondaryContainer = Color(0xFF21533F),
    tertiary = Color(0xFFA16207), onTertiary = Color.White,
    inverseSurface = Color(0xFF2B312D), inverseOnSurface = Color(0xFFEEF0EA), inversePrimary = Color(0xFF8FC9AD),
    background = Color(0xFFF2F3EF), onBackground = Color(0xFF1F2621),
    surface = Color(0xFFF7F8F4), onSurface = Color(0xFF1F2621),
    surfaceVariant = Color(0xFFE9EBE5), onSurfaceVariant = Color(0xFF5C655E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFDFDFB),
    surfaceContainer = Color(0xFFF7F8F4), surfaceContainerHigh = Color(0xFFEEF0EA),
    surfaceContainerHighest = Color(0xFFE9EBE5),
    outline = Color(0xFFC7CCC3), outlineVariant = Color(0xFFE1E4DD),
    error = Color(0xFFA8402F), errorContainer = Color(0xFFF8EBE7), onErrorContainer = Color(0xFF7A2C20),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FC9AD), onPrimary = Color(0xFF0F241A),
    primaryContainer = Color(0xFF1E3228), onPrimaryContainer = Color(0xFFA9D7C0),
    secondary = Color(0xFFB3CCBD), onSecondary = Color(0xFF1F3328),
    secondaryContainer = Color(0xFF1E3228), onSecondaryContainer = Color(0xFFA9D7C0),
    tertiary = Color(0xFFE0C48A), onTertiary = Color(0xFF2A2210),
    inverseSurface = Color(0xFFE8ECE7), inverseOnSurface = Color(0xFF1F2621), inversePrimary = Color(0xFF2D6650),
    background = Color(0xFF131614), onBackground = Color(0xFFE8ECE7),
    surface = Color(0xFF131614), onSurface = Color(0xFFE8ECE7),
    surfaceVariant = Color(0xFF242925), onSurfaceVariant = Color(0xFFA0AAA2),
    surfaceContainerLowest = Color(0xFF0E110F), surfaceContainerLow = Color(0xFF1A1E1B),
    surfaceContainer = Color(0xFF1D211E), surfaceContainerHigh = Color(0xFF242925),
    surfaceContainerHighest = Color(0xFF2B312D),
    outline = Color(0xFF414943), outlineVariant = Color(0xFF2B312D),
    error = Color(0xFFEBA596), errorContainer = Color(0xFF3A2420), onErrorContainer = Color(0xFFF3C7BD),
)

val LoveRed = Color(0xFFE5484D)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    // cửa sổ thật của app: đổi khi xoay máy, gập/mở máy gập, chia đôi màn hình
    val window = LocalWindowInfo.current.containerDpSize
    CompositionLocalProvider(LocalFrame provides Frame(window.width, window.height)) {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, shapes = AppShapes, content = content)
    }
}

/**
 * Lề và khung tính theo kích thước cửa sổ thật thay cho một mẫu cố định: số dp viết trong code là cỡ trên máy
 * rộng 411dp, máy khác nhân theo [scale]. Chữ và vùng chạm 48dp không co giãn, vẫn theo cài đặt cỡ chữ / cỡ hiển thị.
 */
data class Frame(val width: Dp, val height: Dp) {
    /** màn rộng (máy gập, tablet, xoay ngang): nội dung căn giữa, rộng tối đa [MaxContent] */
    val contentWidth = min(width, MaxContent)
    val scale = (contentWidth / 411.dp).coerceIn(0.8f, 1.2f)
    /** lề trái/phải của màn và đệm trong thẻ */
    val gutter = 16.dp * scale
    /** ảnh lớn đầu trang chi tiết: không quá 40% chiều cao để xoay ngang vẫn thấy nội dung */
    val hero = min(280.dp * scale, height * 0.4f)

    companion object {
        val MaxContent = 600.dp
    }
}

val LocalFrame = staticCompositionLocalOf { Frame(411.dp, 900.dp) }

/** Cỡ khung (ảnh, thẻ, popup) theo bề ngang màn hình thật */
val Dp.scaled: Dp
    @Composable @ReadOnlyComposable get() = this * LocalFrame.current.scale

/** Lề trái/phải của màn theo bề ngang màn hình thật */
val gutter: Dp
    @Composable @ReadOnlyComposable get() = LocalFrame.current.gutter

// Icon Material không có trong material-icons-core
fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()

val RestaurantIcon = icon(
    "Restaurant",
    "M11,9H9V2H7v7H5V2H3v7c0,2.12 1.66,3.84 3.75,3.97V22h2.5v-9.03C11.34,12.84 13,11.12 13,9V2h-2V9zM16,6v8h2.5v8H21V2C18.24,2 16,4.24 16,6z",
)
val QrScanIcon = icon(
    "QrScan",
    "M9.5,6.5v3h-3v-3H9.5M11,5H5v6h6V5L11,5zM9.5,14.5v3h-3v-3H9.5M11,13H5v6h6V13L11,13zM17.5,6.5v3h-3v-3H17.5M19,5h-6v6h6V5L19,5zM13,13h1.5v1.5H13V13zM14.5,14.5H16V16h-1.5V14.5zM16,13h1.5v1.5H16V13zM13,16h1.5v1.5H13V16zM14.5,17.5H16V19h-1.5V17.5zM16,16h1.5v1.5H16V16zM17.5,14.5H19V16h-1.5V14.5zM17.5,17.5H19V19h-1.5V17.5zM22,7h-2V4h-3V2h5V7zM22,22v-5h-2v3h-3v2H22zM2,22h5v-2H4v-3H2V22zM2,2v5h2V4h3V2H2z",
)
val CameraIcon = icon(
    "PhotoCamera",
    "M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM8.8,12a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0z",
)
val HistoryIcon = icon(
    "History",
    "M13,3c-4.97,0 -9,4.03 -9,9L1,12l3.89,3.89 0.07,0.14L9,12L6,12c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08L13.5,8L12,8z",
)
val EditIcon = icon(
    "Edit",
    "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83 3.75,3.75 1.83,-1.83z",
)
val MapIcon = icon(
    "Map",
    "M20.5,3l-0.16,0.03L15,5.1L9,3L3.36,4.9c-0.21,0.07 -0.36,0.25 -0.36,0.48V20.5c0,0.28 0.22,0.5 0.5,0.5l0.16,-0.03L9,18.9l6,2.1l5.64,-1.9c0.21,-0.07 0.36,-0.25 0.36,-0.48V3.5C21,3.22 20.78,3 20.5,3zM15,19l-6,-2.11V5l6,2.11V19z",
)
val ForumIcon = icon(
    "Forum",
    "M21,6h-2v9H6v2c0,0.55 0.45,1 1,1h11l4,4V7c0,-0.55 -0.45,-1 -1,-1zm-4,6V3c0,-0.55 -0.45,-1 -1,-1H3c-0.55,0 -1,0.45 -1,1v14l4,-4h10c0.55,0 1,-0.45 1,-1z",
)

// ================= tải dữ liệu =================

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val data: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

fun errorText(e: Exception) = (e as? ApiException)?.message ?: "Dữ liệu trả về không hợp lệ."

class Loader<T>(private val scope: CoroutineScope, private val block: suspend (refresh: Boolean) -> T) {
    var state by mutableStateOf<Load<T>>(Load.Loading)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var job: Job? = null

    /** refresh = true: giữ dữ liệu cũ trên màn hình trong lúc tải lại (kéo để làm mới) */
    fun load(refresh: Boolean = false) {
        job?.cancel()
        job = scope.launch {
            if (refresh && state is Load.Ok) refreshing = true else state = Load.Loading
            state = try {
                Load.Ok(block(refresh))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Err(errorText(e))
            } finally {
                refreshing = false
            }
        }
    }
}

@Composable
fun <T> rememberLoader(key: Any?, block: suspend (refresh: Boolean) -> T): Loader<T> {
    val scope = rememberCoroutineScope()
    val loader = remember(key) { Loader(scope, block) }
    LaunchedEffect(loader) { loader.load() }
    return loader
}

/** Danh sách quán phân trang theo GET /stores?q=&page= */
class StorePager(private val scope: CoroutineScope, private val q: String) {
    val items = mutableStateListOf<Store>()
    var total by mutableStateOf(-1)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var page = 1
    val done get() = total >= 0 && items.size >= total

    fun more() {
        if (loading || done) return
        loading = true
        error = null
        scope.launch {
            try {
                val p = Api.stores(q, page)
                val seen = items.mapTo(HashSet()) { it.id }
                items += p.items.filter { seen.add(it.id) }
                total = if (p.items.isEmpty()) items.size else p.total
                page++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = errorText(e)
            } finally {
                loading = false
            }
        }
    }

    fun reset() {
        items.clear()
        total = -1
        page = 1
        more()
    }
}

@Composable
fun rememberStorePager(q: String): StorePager {
    val scope = rememberCoroutineScope()
    return remember(q) { StorePager(scope, q) }
}

/** Cuối danh sách quán: tự tải trang tiếp khi cuộn tới, lỗi thì có nút thử lại */
fun LazyListScope.pagerFooter(pager: StorePager, empty: @Composable () -> Unit) {
    item(key = "footer") {
        // key cả pager: đổi từ khoá thì pager mới vẫn có 0 quán, chỉ key theo size sẽ không tải trang đầu
        LaunchedEffect(pager, pager.items.size) { pager.more() }
        val err = pager.error
        when {
            err != null -> ErrorState(err, onRetry = pager::more)
            pager.loading || !pager.done -> Loading(Modifier.height(96.dp))
            pager.items.isEmpty() -> empty()
            else -> Text(
                "Đã hiện hết ${pager.total} quán",
                Modifier.fillMaxWidth().padding(24.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ================= ảnh mạng =================

// ponytail: cache ảnh trong RAM, không có cache đĩa; thêm Coil nếu cần cache lâu dài
private val images = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

private fun decode(url: String, maxSide: Int = 1080): Bitmap? = downscale(URL(url).openStream().use { it.readBytes() }, maxSide)

/** Đọc ảnh người dùng chọn rồi nén JPEG, lỗi thì báo bằng ApiException để form hiện thông báo */
suspend fun readJpeg(context: Context, uri: Uri, maxSide: Int): ByteArray = withContext(Dispatchers.IO) {
    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()?.let { toJpeg(it, maxSide) }
} ?: throw ApiException(0, "Không đọc được ảnh này, chọn ảnh khác giúp mình.")

/**
 * Chọn nhiều ảnh: tải ngay lên server (POST /uploads, server đẩy lên Cloudflare R2), giữ link để gửi vào image_urls.
 * Trả true khi đang tải để form khoá nút gửi.
 */
@Composable
fun ImagePicker(urls: List<String>, onChange: (List<String>) -> Unit, max: Int, enabled: Boolean = true): Boolean {
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // max > 1 là yêu cầu của PickMultipleVisualMedia; máy không có photo picker thì không giới hạn nên cắt bớt
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max)) { uris ->
        val picked = uris.take(max - urls.size)
        if (picked.isEmpty()) return@rememberLauncherForActivityResult
        uploading = true
        error = null
        scope.launch {
            var current = urls
            try {
                // tuần tự để giữ đúng thứ tự đã chọn
                for (uri in picked) {
                    current = current + Api.upload(readJpeg(context, uri, 1280))
                    onChange(current)
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { error = errorText(e)
            } finally { uploading = false }
        }
    }
    val canEdit = enabled && !uploading
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            urls.forEachIndexed { i, url ->
                Box(Modifier.size(88.dp.scaled).clip(RoundedCornerShape(12.dp))) {
                    NetImage(url, Modifier.fillMaxSize(), "Ảnh ${i + 1}")
                    IconButton(onClick = { onChange(urls - url) }, enabled = canEdit, modifier = Modifier.align(Alignment.TopEnd).size(40.dp)) {
                        Icon(Icons.Filled.Close, "Bỏ ảnh ${i + 1}", Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(4.dp), tint = Color.White)
                    }
                }
            }
            if (urls.size < max) Surface(
                onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = canEdit,
                modifier = Modifier.size(88.dp.scaled),
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (uploading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (uploading) "Đang tải…" else "Thêm ảnh", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("${urls.size}/$max ảnh", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    return uploading
}

/** Ảnh chọn từ máy / vừa chụp -> JPEG nhỏ gọn, đúng chiều, để tải lên (server giới hạn 5MB) */
fun toJpeg(bytes: ByteArray, maxSide: Int): ByteArray? = downscale(bytes, maxSide)?.let { b ->
    ByteArrayOutputStream().also { upright(b, bytes).compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}

/** BitmapFactory bỏ qua EXIF: ảnh camera chụp dọc thường lưu nằm ngang kèm cờ xoay, xoay lại theo cờ đó */
// ponytail: bỏ qua cờ lật gương (EXIF FLIP/TRANSPOSE, hiếm gặp)
private fun upright(b: Bitmap, bytes: ByteArray): Bitmap {
    val orientation = runCatching { ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }.getOrDefault(0)
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return b
    }
    return Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees) }, true)
}

private fun downscale(bytes: ByteArray, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
fun NetImage(url: String?, modifier: Modifier = Modifier, contentDescription: String? = null) {
    // key(url): cùng một ô ảnh đổi sang URL khác (thẻ bài đăng, xoá ảnh trong ImagePicker) thì không giữ ảnh cũ
    val cached = remember(url) { url?.let { images.get(it)?.asImageBitmap() } }
    var failed by remember(url) { mutableStateOf(false) }
    val bitmap by key(url) {
        produceState<ImageBitmap?>(cached, url) {
            if (value != null || url == null) return@produceState
            val loaded = withContext(Dispatchers.IO) { runCatching { decode(url) }.getOrNull() }
                ?.also { images.put(url, it) }?.asImageBitmap()
            if (loaded == null) failed = true else value = loaded
        }
    }
    val b = bitmap
    val loading = url != null && b == null && !failed
    // Hiệu ứng hiện dần khi ảnh vừa tải xong từ mạng (ảnh đã có trong RAM thì hiện ngay)
    val alpha by animateFloatAsState(if (b != null) 1f else 0f, tween(if (cached != null) 0 else 250), label = "imgAlpha")
    val c = MaterialTheme.colorScheme
    Box(modifier.background(c.surfaceVariant), contentAlignment = Alignment.Center) {
        if (loading) ShimmerBox(Modifier.fillMaxSize())
        if (b != null) {
            Image(b, contentDescription, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, contentScale = ContentScale.Crop)
        } else if (!loading) {
            Icon(RestaurantIcon, null, Modifier.size(28.dp), tint = c.outline)
        }
    }
}

/** Ánh sáng quét ngang nhẹ nhàng trong lúc chờ tải ảnh; tắt nếu hệ thống tắt hiệu ứng động */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val moving = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val c = MaterialTheme.colorScheme
    if (!moving) {
        Box(modifier.background(c.surfaceVariant))
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
    Box(
        modifier.background(
            Brush.linearGradient(
                colors = listOf(c.surfaceVariant, c.surfaceContainerHighest, c.surfaceVariant),
                start = Offset(progress * 400f, 0f),
                end = Offset((progress + 0.8f) * 400f, 200f),
            ),
        ),
    )
}

/** Ảnh lớn đầu trang chi tiết, vuốt ngang để xem các ảnh, kèm nút quay lại + yêu thích (null: không có nút) */
@Composable
fun Hero(images: List<String>, title: String, onBack: () -> Unit, favorite: Saved?) {
    val pager = rememberPagerState { maxOf(images.size, 1) }
    Box(Modifier.fillMaxWidth().height(LocalFrame.current.hero)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            NetImage(images.getOrNull(i), Modifier.fillMaxSize(), contentDescription = "Ảnh ${i + 1} của $title")
        }
        // Phủ bóng mờ nhẹ hai đầu để nút nổi và chấm chỉ báo luôn rõ trên mọi nền ảnh
        Box(
            Modifier.fillMaxWidth().height(96.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))),
        )
        Box(
            Modifier.fillMaxWidth().height(72.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))),
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shadowElevation = 4.dp,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
            }
            if (favorite != null) Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shadowElevation = 4.dp,
            ) {
                FavoriteButton(favorite)
            }
        }
        if (images.size > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(minOf(images.size, 8)) { i ->
                    val active = pager.currentPage == i
                    val w by animateDpAsState(if (active) 20.dp else 6.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "dot")
                    Box(Modifier.height(6.dp).width(w).clip(CircleShape).background(Color.White.copy(alpha = if (active) 0.95f else 0.5f)))
                }
            }
            Surface(
                Modifier.align(Alignment.BottomEnd).padding(12.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.6f),
                contentColor = Color.White,
            ) {
                Text("${pager.currentPage + 1}/${images.size}", Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ================= thành phần dùng chung =================

/** Thẻ bề mặt thống nhất trên toàn ứng dụng: bo góc 16dp, viền mảnh, chạm có độ nảy đàn hồi */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(16.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    content: @Composable () -> Unit,
) {
    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            if (pressed) 0.98f else 1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "cardScale",
        )
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            shape = shape,
            color = color,
            border = border,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
            content = content,
        )
    }
}

/** Nút hành động chính tô gradient màu nhấn "lá dứa", bóng đổ cùng tông và hiệu ứng nảy khi chạm */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled && !busy) 0.97f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "btnScale",
    )
    val active = enabled && !busy
    val bg = if (active) {
        Brush.linearGradient(listOf(c.primary, lerp(c.primary, c.inversePrimary, 0.28f)))
    } else {
        Brush.linearGradient(listOf(c.surfaceVariant, c.surfaceVariant))
    }
    Button(
        onClick = onClick,
        enabled = active,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(52.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (active) Modifier.shadow(10.dp, shape, ambientColor = c.primary, spotColor = c.primary) else Modifier)
            .background(bg, shape),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = c.onPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = c.onSurfaceVariant,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = c.onPrimary, strokeWidth = 2.dp)
        } else {
            Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (icon != null) {
                Spacer(Modifier.width(8.dp))
                Icon(icon, null, Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FavoriteButton(item: Saved) {
    val on = Local.isFavorite(item.kind, item.id)
    val scale by animateFloatAsState(
        if (on) 1.15f else 1f,
        spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
        label = "favScale",
    )
    val tint by animateColorAsState(if (on) LoveRed else MaterialTheme.colorScheme.onSurface, label = "favTint")
    IconToggleButton(checked = on, enabled = !Local.busy, onCheckedChange = { Local.toggleFavorite(item) }) {
        Icon(
            if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (on) "Bỏ khỏi yêu thích" else "Thêm vào yêu thích",
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            tint = tint,
        )
    }
}

@Composable
fun BackBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) = TopAppBar(
    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
    actions = { actions() },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = gutter, end = gutter / 2, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        action?.invoke()
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier.fillMaxSize()) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)
}

@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, onRetry: () -> Unit) = Column(
    modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        message,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(onClick = onRetry, Modifier.padding(top = 12.dp)) { Text("Thử lại") }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) = Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
    ) {
        Icon(icon, null, Modifier.padding(20.dp).size(36.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    Text(
        body,
        Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    if (actionLabel != null) Button(onClick = onAction, Modifier.padding(top = 16.dp), shape = RoundedCornerShape(14.dp)) { Text(actionLabel) }
}

/** Trạng thái mở cửa bằng chữ + chấm màu (không chỉ dựa vào màu) */
@Composable
fun OpenBadge(store: Store) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = if (store.isOpen) c.primaryContainer else c.surfaceVariant,
        contentColor = if (store.isOpen) c.onPrimaryContainer else c.onSurfaceVariant,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(6.dp).clip(CircleShape)
                    .background(if (store.isOpen) c.primary else c.onSurfaceVariant.copy(alpha = 0.6f)),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (store.isOpen) "Đang mở · đến ${store.closeTime}" else "Đã đóng · mở lúc ${store.openTime}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (store.isOpen) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}

@Composable
fun RatingLine(rating: Double, count: Int) {
    val label = if (count == 0) "Chưa có đánh giá" else "${formatRating(rating)} ($count)"
    Row(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = if (count == 0) label else "Đánh giá ${formatRating(rating)} trên 5, $count lượt"
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Star, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StoreCard(store: Store, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetImage(store.images.firstOrNull(), Modifier.size(84.dp.scaled).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(store.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(Local.myPlace?.distanceTo(store)?.let(::formatDistance), store.address).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // FlowRow: máy hẹp thì đánh giá xuống dòng, Row sẽ bóp chữ thành cột dọc
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    OpenBadge(store)
                    RatingLine(store.rating, store.ratingCount)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.padding(start = 4.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Ảnh bìa của món: menu không kèm ảnh nên tải GET /foods/:id (có cache) */
@Composable
fun foodCover(id: Long): String? = produceState<String?>(null, id) {
    value = runCatching { Api.food(id).images.firstOrNull() }.getOrNull()
}.value

/** Dòng món trong kết quả tìm kiếm */
@Composable
fun FoodRow(hit: FoodHit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cover = foodCover(hit.foodId)
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetImage(cover, Modifier.size(60.dp.scaled).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(hit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (hit.offersLoaded) listOfNotNull(hit.minPrice?.let { "Từ ${formatPrice(it)}" }, "${hit.storeCount} quán").joinToString(" · ")
                    else "Xem giá và quán bán",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hit.offersLoaded && hit.minPrice != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (hit.offersLoaded && hit.minPrice != null) FontWeight.Medium else FontWeight.Normal,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Dòng mục đã lưu (yêu thích / đã xem) */
@Composable
fun SavedRow(item: Saved, modifier: Modifier = Modifier, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetImage(item.image, Modifier.size(60.dp.scaled).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        if (item.kind == "store") "Quán ăn" else "Món ăn",
                        Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                item.sub?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing()
        }
    }
}
