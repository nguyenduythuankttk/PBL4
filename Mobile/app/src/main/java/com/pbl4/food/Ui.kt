@file:OptIn(ExperimentalMaterial3Api::class)

package com.pbl4.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URL

// ================= theme =================
// Tông "lá dứa" giống web admin (Web/src/index.css), vàng ấm cho sao đánh giá.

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

@Composable
fun AppTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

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
val HistoryIcon = icon(
    "History",
    "M13,3c-4.97,0 -9,4.03 -9,9L1,12l3.89,3.89 0.07,0.14L9,12L6,12c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08L13.5,8L12,8z",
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
                Box(Modifier.size(88.dp).clip(RoundedCornerShape(12.dp))) {
                    NetImage(url, Modifier.fillMaxSize(), "Ảnh ${i + 1}")
                    IconButton(onClick = { onChange(urls - url) }, enabled = canEdit, modifier = Modifier.align(Alignment.TopEnd).size(40.dp)) {
                        Icon(Icons.Filled.Close, "Bỏ ảnh ${i + 1}", Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(4.dp), tint = Color.White)
                    }
                }
            }
            if (urls.size < max) Surface(
                onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = canEdit,
                modifier = Modifier.size(88.dp),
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

/** Ảnh chọn từ máy -> JPEG nhỏ gọn để tải lên (server giới hạn 5MB) */
// ponytail: BitmapFactory bỏ qua EXIF xoay ảnh; dùng ImageDecoder (API 28+) nếu ảnh chụp bị xoay ngang
fun toJpeg(bytes: ByteArray, maxSide: Int): ByteArray? = downscale(bytes, maxSide)?.let { b ->
    ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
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
    val bitmap by produceState<ImageBitmap?>(url?.let { images.get(it)?.asImageBitmap() }, url) {
        if (value != null || url == null) return@produceState
        value = withContext(Dispatchers.IO) { runCatching { decode(url) }.getOrNull() }
            ?.also { images.put(url, it) }?.asImageBitmap()
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) {
            Image(b, contentDescription, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(RestaurantIcon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.outline)
        }
    }
}

/** Ảnh lớn đầu trang chi tiết, vuốt ngang để xem các ảnh, kèm nút quay lại + yêu thích */
@Composable
fun Hero(images: List<String>, title: String, onBack: () -> Unit, favorite: Saved) {
    val pager = rememberPagerState { maxOf(images.size, 1) }
    Box(Modifier.fillMaxWidth().height(280.dp)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            NetImage(images.getOrNull(i), Modifier.fillMaxSize(), contentDescription = "Ảnh ${i + 1} của $title")
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                FavoriteButton(favorite)
            }
        }
        if (images.size > 1) {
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

@Composable
fun FavoriteButton(item: Saved) {
    val on = Local.isFavorite(item.kind, item.id)
    IconToggleButton(checked = on, enabled = !Local.busy, onCheckedChange = { Local.toggleFavorite(item) }) {
        Icon(
            if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (on) "Bỏ khỏi yêu thích" else "Thêm vào yêu thích",
            tint = if (on) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun BackBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) = TopAppBar(
    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
    actions = { actions() },
)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        action?.invoke()
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier.fillMaxSize()) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(Modifier.size(32.dp))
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
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        Icon(icon, null, Modifier.padding(16.dp).size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(
        body,
        Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    if (actionLabel != null) Button(onClick = onAction, Modifier.padding(top = 16.dp)) { Text(actionLabel) }
}

/** Trạng thái mở cửa bằng chữ (không chỉ dựa vào màu) */
@Composable
fun OpenBadge(store: Store) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = if (store.isOpen) c.primaryContainer else c.surfaceVariant,
        contentColor = if (store.isOpen) c.onPrimaryContainer else c.onSurfaceVariant,
    ) {
        Text(
            if (store.isOpen) "Đang mở · đến ${store.closeTime}" else "Đã đóng · mở lúc ${store.openTime}",
            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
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
        Spacer(Modifier.width(2.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StoreCard(store: Store, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetImage(store.images.firstOrNull(), Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(store.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(Local.myPlace?.distanceTo(store)?.let(::formatDistance), store.address).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OpenBadge(store)
                RatingLine(store.rating, store.ratingCount)
            }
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
fun FoodRow(hit: FoodHit, onClick: () -> Unit) {
    val cover = foodCover(hit.foodId)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetImage(cover, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(hit.name, style = MaterialTheme.typography.titleSmall)
            Text(
                if (hit.offersLoaded) listOfNotNull(hit.minPrice?.let { "Từ ${formatPrice(it)}" }, "${hit.storeCount} quán").joinToString(" · ")
                else "Xem giá và quán bán",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Dòng mục đã lưu (yêu thích / đã xem) */
@Composable
fun SavedRow(item: Saved, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetImage(item.image, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                if (item.kind == "store") "Quán ăn" else "Món ăn",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.sub?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}
