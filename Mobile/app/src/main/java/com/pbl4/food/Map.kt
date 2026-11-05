package com.pbl4.food

import android.app.Activity
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import vn.vietmap.vietmapsdk.camera.CameraUpdateFactory
import vn.vietmap.vietmapsdk.geometry.LatLng
import vn.vietmap.vietmapsdk.geometry.LatLngBounds
import vn.vietmap.vietmapsdk.maps.VietMapGL
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

// ================= hàm tính thuần cho bản đồ & sương mù (fog of war) =================

/** Bước lưới ~0.0015° (~150 m tại Việt Nam) cho vùng đã khám phá */
const val FOG_CELL_DEG = 0.0015

/** Bán kính khoét sáng quanh mỗi ô đã đến và vị trí hiện tại (~120 m) */
const val FOG_CLEAR_RADIUS_METERS = 120.0

/** Trần số ô lưu trong SharedPreferences (~20.000 ô) */
const val MAX_EXPLORED_CELLS = 20_000

/** Zoom tối thiểu khi chọn một quán, đủ gần để thấy đường quanh popup */
const val MAP_CARD_MIN_ZOOM = 15.0

/** Một ô lưới toạ độ đã làm tròn theo [FOG_CELL_DEG] */
data class GridCell(val latIndex: Int, val lngIndex: Int) {
    fun centerLat(stepDeg: Double = FOG_CELL_DEG): Double = latIndex * stepDeg
    fun centerLng(stepDeg: Double = FOG_CELL_DEG): Double = lngIndex * stepDeg
}

/** Làm tròn vị trí (lat, lng) vào ô lưới gần nhất */
fun toGridCell(lat: Double, lng: Double, stepDeg: Double = FOG_CELL_DEG): GridCell =
    GridCell((lat / stepDeg).roundToInt(), (lng / stepDeg).roundToInt())

/** Lọc các ô nằm trong khung nhìn (nới thêm [marginDeg] để quầng sáng ở mép không bị cắt cụt) */
fun filterCellsInBounds(
    cells: Iterable<GridCell>,
    minLat: Double,
    maxLat: Double,
    minLng: Double,
    maxLng: Double,
    marginDeg: Double = FOG_CELL_DEG * 2,
    stepDeg: Double = FOG_CELL_DEG,
): List<GridCell> {
    val lowLat = minOf(minLat, maxLat) - marginDeg
    val highLat = maxOf(minLat, maxLat) + marginDeg
    val lowLng = minOf(minLng, maxLng) - marginDeg
    val highLng = maxOf(minLng, maxLng) + marginDeg
    val minLatIdx = floor(lowLat / stepDeg).toInt()
    val maxLatIdx = ceil(highLat / stepDeg).toInt()
    val minLngIdx = floor(lowLng / stepDeg).toInt()
    val maxLngIdx = ceil(highLng / stepDeg).toInt()
    return cells.filter { it.latIndex in minLatIdx..maxLatIdx && it.lngIndex in minLngIdx..maxLngIdx }
}

/** Đổi bán kính từ mét sang pixel theo tỉ lệ của bản đồ; bỏ qua hình < 1 px (trả 0f) */
fun metersToPixels(meters: Double, metersPerPixel: Double): Float {
    if (meters <= 0.0 || metersPerPixel <= 0.0 || !metersPerPixel.isFinite()) return 0f
    val px = (meters / metersPerPixel).toFloat()
    return if (px < 1f) 0f else px
}

/** Thêm ô mới vào tập đã đến; nếu vượt [maxCells] thì bỏ các ô cũ nhất */
fun appendExploredCell(
    existing: Collection<GridCell>,
    newCell: GridCell,
    maxCells: Int = MAX_EXPLORED_CELLS,
): Set<GridCell> {
    if (maxCells <= 0) return emptySet()
    val set = LinkedHashSet<GridCell>(existing.size + 1)
    set.addAll(existing)
    set.remove(newCell)
    set.add(newCell)
    while (set.size > maxCells) {
        val first = set.iterator().next()
        set.remove(first)
    }
    return set
}

internal fun encodeExploredCells(cells: Iterable<GridCell>): String {
    val arr = JSONArray()
    cells.forEach { arr.put("${it.latIndex}:${it.lngIndex}") }
    return arr.toString()
}

internal fun decodeExploredCells(raw: String?): Set<GridCell> {
    if (raw.isNullOrBlank()) return emptySet()
    return runCatching {
        val arr = JSONArray(raw)
        val out = LinkedHashSet<GridCell>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            val sep = s.indexOf(':')
            if (sep > 0) {
                val latIdx = s.substring(0, sep).toIntOrNull()
                val lngIdx = s.substring(sep + 1).toIntOrNull()
                if (latIdx != null && lngIdx != null) out.add(GridCell(latIdx, lngIdx))
            }
        }
        out
    }.getOrDefault(emptySet())
}

/** Lọc quán nằm trong khung nhìn bản đồ (nới [expandRatio] ~20% mỗi chiều) */
internal fun filterStoresInBounds(
    stores: List<Store>,
    south: Double,
    north: Double,
    west: Double,
    east: Double,
    expandRatio: Double = 0.2,
): List<Store> {
    val minLat = minOf(south, north)
    val maxLat = maxOf(south, north)
    val minLng = minOf(west, east)
    val maxLng = maxOf(west, east)
    val padLat = (maxLat - minLat).coerceAtLeast(0.001) * expandRatio
    val padLng = (maxLng - minLng).coerceAtLeast(0.001) * expandRatio
    val lowLat = minLat - padLat
    val highLat = maxLat + padLat
    val lowLng = minLng - padLng
    val highLng = maxLng + padLng
    return stores.filter { it.lat in lowLat..highLat && it.lng in lowLng..highLng }
}

internal data class PlacedStore(
    val store: Store,
    val isFavorite: Boolean,
    val showCard: Boolean,
)

/** Mọi quán là ghim tròn, chỉ quán đang chọn hiện popup. Thứ tự vẽ từ dưới lên: ghim thường -> ghim yêu thích -> popup */
internal fun placeStoreMarkers(stores: List<Store>, favIds: Set<Long>, selectedId: Long?): List<PlacedStore> =
    stores.map { PlacedStore(it, isFavorite = it.id in favIds, showCard = it.id == selectedId) }
        .sortedWith(
            compareBy<PlacedStore> { it.showCard }
                .thenBy { it.isFavorite }
                .thenBy { it.store.isOpen }
                .thenBy { it.store.rating },
        )

internal fun storeMarkerDescription(store: Store, isFavorite: Boolean): String {
    val ratingPart = if (store.ratingCount > 0) "${formatRating(store.rating)} sao" else "chưa có đánh giá"
    val openPart = if (store.isOpen) "đang mở" else "đã đóng"
    val favPart = if (isFavorite) ", đã yêu thích" else ""
    return "${store.name}, $ratingPart, $openPart$favPart"
}

// ================= Màn hình Bản đồ =================

@Composable
fun MapScreen(nav: Nav) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = isSystemInDarkTheme()
    val c = MaterialTheme.colorScheme

    val catalog = rememberLoader(Unit) { FoodIndex.get(it) }
    LaunchedEffect(catalog, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (snapshotFlow { catalog.state }.first { it != Load.Loading } is Load.Ok && FoodIndex.stale) {
                catalog.load(refresh = true)
            }
        }
    }

    // Camera mặc định: GPS (nếu đã có quyền) -> Local.myPlace -> Hà Nội (21.028511, 105.804817), zoom 15
    val fallbackPlace = Local.myPlace
    var cameraLat by rememberSaveable { mutableDoubleStateOf(fallbackPlace?.lat ?: 21.028511) }
    var cameraLng by rememberSaveable { mutableDoubleStateOf(fallbackPlace?.lng ?: 105.804817) }
    var cameraZoom by rememberSaveable { mutableDoubleStateOf(15.0) }
    var cameraSeeded by rememberSaveable { mutableStateOf(false) }

    var filter by rememberSaveable { mutableStateOf("all") }
    var selectedStoreId by rememberSaveable { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClearExplored by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var topBarHeightPx by remember { mutableIntStateOf(with(density) { 112.dp.roundToPx() }) }

    val lm = remember { context.getSystemService(LocationManager::class.java) }
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var locationEnabled by remember { mutableStateOf(LocationManagerCompat.isLocationEnabled(lm)) }
    var deniedInSession by rememberSaveable { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<Location?>(null) }

    // Cập nhật lại trạng thái quyền + định vị khi người dùng từ Cài đặt quay về app
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = hasLocationPermission(context)
                locationEnabled = LocationManagerCompat.isLocationEnabled(lm)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Lắng nghe vị trí khi có quyền để vẽ chấm vị trí và tính khoảng cách; nếu bật khám phá thì ghi nhận luôn
    ObserveLocationUpdates(active = granted) { loc ->
        userLocation = loc
        if (Local.exploreEnabled) Local.recordExplored(loc.latitude, loc.longitude)
    }

    var map by remember { mutableStateOf<VietMapGL?>(null) }
    var cameraTick by remember { mutableIntStateOf(0) }

    fun moveCamera(lat: Double, lng: Double, zoom: Double = maxOf(cameraZoom, 15.0), animate: Boolean = true) {
        cameraLat = lat
        cameraLng = lng
        cameraZoom = zoom
        val update = CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom)
        if (animate) map?.animateCamera(update, 450) else map?.moveCamera(update)
    }

    // Lần đầu mở Bản đồ: nếu đã có quyền vị trí thì ưu tiên lấy GPS làm tâm camera đầu
    LaunchedEffect(granted, locationEnabled) {
        if (!granted || !locationEnabled) return@LaunchedEffect
        val loc = currentLocation(context) ?: return@LaunchedEffect
        userLocation = loc
        if (Local.exploreEnabled) Local.recordExplored(loc.latitude, loc.longitude)
        if (!cameraSeeded) {
            cameraSeeded = true
            moveCamera(loc.latitude, loc.longitude, 15.0, animate = false)
        }
    }
    LaunchedEffect(Unit) {
        if (!granted || !locationEnabled) cameraSeeded = true
    }

    var pendingMoveToMyLocation by remember { mutableStateOf(false) }
    var pendingEnableExplore by remember { mutableStateOf(false) }

    fun fetchAndMoveToMyLocation() {
        locationEnabled = LocationManagerCompat.isLocationEnabled(lm)
        if (!locationEnabled) {
            Local.notify("Định vị trên máy đang tắt. Hãy bật vị trí trong Cài đặt.")
            return
        }
        locating = true
        scope.launch {
            val loc = currentLocation(context)
            locating = false
            if (loc != null) {
                userLocation = loc
                if (Local.exploreEnabled) Local.recordExplored(loc.latitude, loc.longitude)
                moveCamera(loc.latitude, loc.longitude, maxOf(cameraZoom, 15.5), animate = true)
            } else {
                Local.notify("Chưa lấy được vị trí hiện tại, thử lại sau nhé.")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val ok = result.values.any { it }
        granted = ok
        locationEnabled = LocationManagerCompat.isLocationEnabled(lm)
        if (ok) {
            deniedInSession = false
            if (pendingEnableExplore) {
                Local.setExplore(true)
            }
            if (pendingMoveToMyLocation || pendingEnableExplore) {
                fetchAndMoveToMyLocation()
            }
        } else {
            deniedInSession = true
        }
        pendingMoveToMyLocation = false
        pendingEnableExplore = false
    }

    fun requestOrOpenSettings(forExplore: Boolean, moveCameraAfter: Boolean) {
        granted = hasLocationPermission(context)
        locationEnabled = LocationManagerCompat.isLocationEnabled(lm)
        if (!granted) {
            val activity = context as? Activity
            val canAsk = activity == null || LOCATION_PERMISSIONS.any {
                ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
            } || (!deniedInSession && !Local.locationAsked)
            if (deniedInSession && !canAsk) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }
            } else {
                pendingEnableExplore = forExplore
                pendingMoveToMyLocation = moveCameraAfter
                permissionLauncher.launch(LOCATION_PERMISSIONS)
            }
            return
        }
        if (!locationEnabled) {
            runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            return
        }
        if (forExplore && !Local.exploreEnabled) {
            Local.setExplore(true)
        }
        if (moveCameraAfter) {
            fetchAndMoveToMyLocation()
        }
    }

    // ponytail: lọc quán và cắt theo khung nhìn ngay trên máy từ danh sách FoodIndex; khi số quán lên hàng nghìn thì chuyển sang GET /stores?bbox= trên Server
    val allStores = (catalog.state as? Load.Ok)?.data?.stores.orEmpty()
    val favIds = remember(Local.favorites) {
        Local.favorites.asSequence().filter { it.kind == "store" }.mapTo(HashSet()) { it.id }
    }
    val filteredStores = remember(allStores, filter, favIds) {
        when (filter) {
            "fav" -> allStores.filter { it.id in favIds }
            "open" -> allStores.filter { it.isOpen }
            else -> allStores
        }
    }
    val selectedStore = remember(allStores, selectedStoreId) {
        selectedStoreId?.let { id -> allStores.firstOrNull { it.id == id } }
    }

    var placedStores by remember { mutableStateOf<List<PlacedStore>>(emptyList()) }

    fun recomputeVisibleStores(m: VietMapGL) {
        val bounds = m.projection.visibleRegion.latLngBounds
        val inBounds = filterStoresInBounds(
            filteredStores,
            bounds.latitudeSouth,
            bounds.latitudeNorth,
            bounds.longitudeWest,
            bounds.longitudeEast,
            expandRatio = 0.2,
        )
        val withSelected = if (selectedStore != null && selectedStore in filteredStores && inBounds.none { it.id == selectedStore.id }) {
            inBounds + selectedStore
        } else {
            inBounds
        }
        placedStores = placeStoreMarkers(withSelected, favIds, selectedStoreId)
    }

    // onReady chỉ chạy 1 lần nên listener camera giữ bản hàm từ lúc quán chưa tải (0 quán); effect gọi
    // ::recomputeVisibleStores cũng ra 0 quán. Mọi chỗ gọi qua state này để luôn dùng danh sách quán/bộ lọc mới nhất
    val latestRecompute by rememberUpdatedState<(VietMapGL) -> Unit> { recomputeVisibleStores(it) }

    LaunchedEffect(map, filteredStores, favIds, selectedStoreId) {
        map?.let { latestRecompute(it) }
    }

    // Giữ logo + ghi công bản đồ ngay dưới thanh lọc phía trên để không bao giờ bị thẻ che
    LaunchedEffect(map, topBarHeightPx) {
        val m = map ?: return@LaunchedEffect
        val sidePx = with(density) { 16.dp.roundToPx() }
        val topPx = topBarHeightPx + with(density) { 6.dp.roundToPx() }
        m.uiSettings.setLogoGravity(Gravity.TOP or Gravity.START)
        m.uiSettings.setLogoMargins(sidePx, topPx, 0, 0)
        m.uiSettings.setAttributionGravity(Gravity.TOP or Gravity.END)
        m.uiSettings.setAttributionMargins(0, topPx, sidePx, 0)
    }

    fun selectFavoriteFilter() {
        filter = "fav"
        if (selectedStoreId != null && selectedStoreId !in favIds) selectedStoreId = null
        val favStores = allStores.filter { it.id in favIds }
        val m = map ?: return
        if (favStores.size == 1) {
            moveCamera(favStores[0].lat, favStores[0].lng, 16.0, animate = true)
        } else if (favStores.size > 1) {
            val minLat = favStores.minOf { it.lat }
            val maxLat = favStores.maxOf { it.lat }
            val minLng = favStores.minOf { it.lng }
            val maxLng = favStores.maxOf { it.lng }
            if (maxLat - minLat < 0.0002 && maxLng - minLng < 0.0002) {
                moveCamera(favStores[0].lat, favStores[0].lng, 16.0, animate = true)
            } else {
                val bounds = LatLngBounds.Builder().includes(favStores.map { LatLng(it.lat, it.lng) }).build()
                val padPx = with(density) { 72.dp.roundToPx() }
                m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padPx), 550)
            }
        }
    }

    val exploredCells = Local.exploredCells
    val fogColor = Color.Black.copy(alpha = if (dark) 0.64f else 0.5f)

    Box(Modifier.fillMaxSize()) {
        // 1. Lớp bản đồ nền (SDK Vietmap, chỉ xem, không ghi Local.saveMyPlace); ẩn địa điểm nền, chỉ còn quán của app
        MapLibreView(Modifier.fillMaxSize()) { m ->
            map = m
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(cameraLat, cameraLng), cameraZoom))
            applyMapStyle(m, hidePoi = true)
            m.addOnCameraMoveListener {
                cameraTick++
            }
            m.addOnCameraIdleListener {
                m.cameraPosition.target?.let {
                    cameraLat = it.latitude
                    cameraLng = it.longitude
                }
                cameraZoom = m.cameraPosition.zoom
                cameraTick++
                latestRecompute(m)
            }
            m.addOnMapClickListener {
                selectedStoreId = null
                true
            }
            latestRecompute(m)
        }

        // 2. Lớp phủ tối vùng chưa đến (fog of war): nằm DƯỚI chấm vị trí và thẻ/ghim quán
        Canvas(
            Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = cameraTick // đọc state đếm camera để chỉ vẽ lại khi kéo/zoom, không recompose
            val m = map ?: return@Canvas
            if (exploredCells.isEmpty()) return@Canvas
            val proj = m.projection
            val bounds = proj.visibleRegion.latLngBounds
            val visibleCells = filterCellsInBounds(
                exploredCells,
                bounds.latitudeSouth,
                bounds.latitudeNorth,
                bounds.longitudeWest,
                bounds.longitudeEast,
            )
            drawRect(fogColor)

            fun punchHole(lat: Double, lng: Double) {
                val radiusPx = metersToPixels(FOG_CLEAR_RADIUS_METERS, proj.getMetersPerPixelAtLatitude(lat))
                if (radiusPx <= 0f) return
                val pt = proj.toScreenLocation(LatLng(lat, lng))
                val center = Offset(pt.x, pt.y)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Black,
                        0.55f to Color.Black.copy(alpha = 0.88f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = radiusPx,
                    ),
                    radius = radiusPx,
                    center = center,
                    blendMode = BlendMode.DstOut,
                )
            }

            visibleCells.forEach { cell ->
                punchHole(cell.centerLat(), cell.centerLng())
            }
            // Luôn khoét sáng quanh vị trí hiện tại
            if (granted) {
                userLocation?.let { loc -> punchHole(loc.latitude, loc.longitude) }
            }
        }

        // 3. Chấm vị trí người dùng (chỉ hiện khi có quyền)
        val currentLoc = userLocation
        if (granted && currentLoc != null && map != null) {
            UserLocationDot(
                lat = currentLoc.latitude,
                lng = currentLoc.longitude,
                map = map!!,
                cameraTick = { cameraTick },
            )
        }

        // 4. Lớp ghim quán ăn; quán đang chọn hiện popup ngay trên ghim
        val activeMap = map
        if (activeMap != null) {
            val refLat = currentLoc?.latitude ?: Local.myPlace?.lat
            val refLng = currentLoc?.longitude ?: Local.myPlace?.lng
            placedStores.forEach { placed ->
                key(placed.store.id) {
                    StoreMapMarker(
                        placed = placed,
                        selected = placed.store.id == selectedStoreId,
                        map = activeMap,
                        cameraTick = { cameraTick },
                        distance = if (placed.showCard && refLat != null && refLng != null) {
                            distanceMeters(refLat, refLng, placed.store.lat, placed.store.lng)
                        } else {
                            null
                        },
                        onOpen = { nav.go("store/${placed.store.id}") },
                        onClick = {
                            selectedStoreId = placed.store.id
                            val targetZoom = maxOf(activeMap.cameraPosition.zoom, MAP_CARD_MIN_ZOOM)
                            moveCamera(placed.store.lat, placed.store.lng, targetZoom, animate = true)
                        },
                    )
                }
            }
        }

        // 5. Thanh lọc trên cùng + nút tìm kiếm + menu ⋮ + trạng thái gọn
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { topBarHeightPx = it.height }
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(28.dp),
                    color = c.surfaceContainerLowest.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, c.outlineVariant),
                ) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MapFilterChip(
                            selected = filter == "all",
                            label = "Tất cả",
                            onClick = { filter = "all" },
                        )
                        MapFilterChip(
                            selected = filter == "fav",
                            label = "♥ Yêu thích",
                            selectedColor = LoveRed.copy(alpha = 0.16f),
                            selectedTextColor = LoveRed,
                            onClick = ::selectFavoriteFilter,
                        )
                        MapFilterChip(
                            selected = filter == "open",
                            label = "Đang mở",
                            onClick = { filter = "open" },
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = c.surfaceContainerLowest.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, c.outlineVariant),
                ) {
                    IconButton(onClick = { nav.go("search") }) {
                        Icon(Icons.Filled.Search, "Tìm kiếm món ăn, quán ăn", tint = c.primary)
                    }
                }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = c.surfaceContainerLowest.copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, c.outlineVariant),
                    ) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, "Tuỳ chọn bản đồ", tint = c.onSurface)
                        }
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (Local.exploreEnabled) "Tắt ghi nơi đã đến" else "Bật ghi nơi đã đến") },
                            onClick = {
                                menuOpen = false
                                Local.dismissExplorePrompt()
                                if (Local.exploreEnabled) {
                                    Local.setExplore(false)
                                    Local.notify("Đã tắt ghi nơi đã đến.")
                                } else {
                                    requestOrOpenSettings(forExplore = true, moveCameraAfter = false)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Xoá vùng đã khám phá") },
                            enabled = exploredCells.isNotEmpty(),
                            onClick = {
                                menuOpen = false
                                confirmClearExplored = true
                            },
                        )
                    }
                }
            }

            // Chip nhắc bật vị trí khi bị từ chối quyền, tắt định vị máy, hoặc đã đóng thẻ mời mà chưa bật
            val showEnableLocationChip = (!granted || !locationEnabled || !Local.exploreEnabled) &&
                (Local.exploreDismissed || deniedInSession || (granted && !locationEnabled))
            if (showEnableLocationChip) {
                AssistChip(
                    onClick = { requestOrOpenSettings(forExplore = true, moveCameraAfter = true) },
                    label = {
                        Text(
                            when {
                                !granted -> "Bật vị trí để khám phá"
                                !locationEnabled -> "Định vị đang tắt · Bật vị trí để khám phá"
                                else -> "Bật vị trí để khám phá"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(MyLocationIcon, null, Modifier.size(16.dp), tint = c.primary)
                    },
                    shape = RoundedCornerShape(50),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = c.surfaceContainerLowest.copy(alpha = 0.94f),
                        labelColor = c.onSurface,
                    ),
                    border = BorderStroke(1.dp, c.outlineVariant),
                )
            }

            // Trạng thái đang tải / lỗi / trống yêu thích hiện gọn trên bản đồ, không chặn kéo bản đồ
            when (val st = catalog.state) {
                Load.Loading -> Surface(
                    shape = RoundedCornerShape(50),
                    color = c.surfaceContainerLowest.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, c.outlineVariant),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Đang tải danh sách quán…", style = MaterialTheme.typography.labelMedium)
                    }
                }
                is Load.Err -> AppCard(
                    Modifier.fillMaxWidth(),
                    color = c.surfaceContainerLowest.copy(alpha = 0.96f),
                ) {
                    ErrorState(st.message) { catalog.load() }
                }
                is Load.Ok -> if (filter == "fav" && filteredStores.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.surfaceContainerLowest.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, c.outlineVariant),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Favorite, null, Modifier.size(18.dp), tint = LoveRed)
                            Text(
                                "Chưa có quán yêu thích. Thả tim ♥ ở quán bạn thích để lưu và xem trên bản đồ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // 6. Góc dưới phải: FAB "Vị trí của tôi" + thẻ mời khám phá hoặc thẻ chi tiết quán ở đáy
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FloatingActionButton(
                onClick = { requestOrOpenSettings(forExplore = false, moveCameraAfter = true) },
                modifier = Modifier.align(Alignment.End),
                shape = CircleShape,
                containerColor = c.surfaceContainerLowest,
                contentColor = c.primary,
            ) {
                if (locating) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(MyLocationIcon, "Vị trí của tôi")
                }
            }

            // Thẻ mời lần đầu vào Bản đồ mà chưa bật khám phá (không tự bật hộp thoại hệ thống ngay)
            val showInviteCard = !Local.exploreEnabled && !Local.exploreDismissed && selectedStore == null
            AnimatedVisibility(
                visible = showInviteCard,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                ExploreInviteCard(
                    onEnable = {
                        Local.dismissExplorePrompt()
                        requestOrOpenSettings(forExplore = true, moveCameraAfter = true)
                    },
                    onLater = {
                        Local.dismissExplorePrompt()
                    },
                )
            }
        }
    }

    if (confirmClearExplored) {
        AlertDialog(
            onDismissRequest = { confirmClearExplored = false },
            title = { Text("Xoá vùng đã khám phá?") },
            text = { Text("Dữ liệu những nơi bạn đã đi qua trên máy này sẽ bị xoá và bản đồ sẽ phủ tối lại từ đầu.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        Local.clearExplored()
                        confirmClearExplored = false
                        Local.notify("Đã xoá vùng đã khám phá.")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.error),
                ) { Text("Xoá") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearExplored = false }) { Text("Huỷ") }
            },
        )
    }
}

@Composable
private fun MapFilterChip(
    selected: Boolean,
    label: String,
    selectedColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedTextColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        },
        shape = RoundedCornerShape(50),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedColor,
            selectedLabelColor = selectedTextColor,
        ),
    )
}

/** Chấm vị trí người dùng màu primary kèm vòng lan toả nhẹ, neo theo toạ độ màn hình */
@Composable
private fun UserLocationDot(
    lat: Double,
    lng: Double,
    map: VietMapGL,
    cameraTick: () -> Int,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val boxSizePx = with(density) { 48.dp.roundToPx() }
    val moving = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val pulse = if (moving) {
        val transition = rememberInfiniteTransition(label = "userPulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
            label = "pulseFrac",
        ).value
    } else {
        0.35f
    }
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(48.dp)
            .zIndex(0.5f)
            .offset {
                @Suppress("UNUSED_VARIABLE")
                val tick = cameraTick()
                val pt = map.projection.toScreenLocation(LatLng(lat, lng))
                IntOffset(pt.x.roundToInt() - boxSizePx / 2, pt.y.roundToInt() - boxSizePx / 2)
            }
            .semantics { contentDescription = "Vị trí hiện tại của bạn" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2f
            val r = maxR * (0.35f + 0.65f * pulse)
            drawCircle(
                color = primary.copy(alpha = (1f - pulse) * 0.38f),
                radius = r,
            )
            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
            )
            drawCircle(
                color = primary,
                radius = 6.5.dp.toPx(),
            )
        }
    }
}

/** Ghim tròn 32dp của quán; quán đang chọn thành popup có đuôi chỉ đúng toạ độ, chạm popup để mở trang quán */
@Composable
private fun StoreMapMarker(
    placed: PlacedStore,
    selected: Boolean,
    map: VietMapGL,
    cameraTick: () -> Int,
    distance: Double?,
    onOpen: () -> Unit,
    onClick: () -> Unit,
) {
    val store = placed.store
    val isFav = placed.isFavorite
    val showCard = placed.showCard
    val density = LocalDensity.current
    val cardWidth = 320.dp.scaled
    var sizePx by remember(showCard) {
        mutableStateOf(
            with(density) {
                if (showCard) IntSize(cardWidth.roundToPx(), 182.dp.roundToPx())
                else IntSize(48.dp.roundToPx(), 48.dp.roundToPx())
            },
        )
    }

    val appearScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "markerScale",
    )
    val cardAnim by animateFloatAsState(
        targetValue = if (showCard) 1f else 0f,
        animationSpec = tween(180),
        label = "cardAppear",
    )
    val z = when {
        selected -> 4f
        isFav -> 3f
        showCard -> 2f
        else -> 1f
    }
    val desc = remember(store, isFav) { storeMarkerDescription(store, isFav) }
    val c = MaterialTheme.colorScheme

    Box(
        Modifier
            .zIndex(z)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .onSizeChanged { if (it.width > 0 && it.height > 0) sizePx = it }
            .offset {
                @Suppress("UNUSED_VARIABLE")
                val tick = cameraTick()
                val pt = map.projection.toScreenLocation(LatLng(store.lat, store.lng))
                val ax = sizePx.width / 2
                val ay = if (showCard) sizePx.height else sizePx.height / 2
                IntOffset(pt.x.roundToInt() - ax, pt.y.roundToInt() - ay)
            }
            .graphicsLayer {
                val s = if (showCard) (0.85f + 0.15f * cardAnim) * appearScale else appearScale
                scaleX = s
                scaleY = s
                alpha = if (showCard) cardAnim.coerceIn(0.6f, 1f) else 1f
                transformOrigin = if (showCard) TransformOrigin(0.5f, 1f) else TransformOrigin.Center
            }
            .semantics(mergeDescendants = true) {
                contentDescription = desc
                role = Role.Button
                this.onClick(label = if (showCard) "Xem chi tiết ${store.name}" else "Xem thông tin ${store.name}") {
                    if (showCard) onOpen() else onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showCard) {
            StoreMapPopupCard(
                store = store,
                isFav = isFav,
                distance = distance,
                onOpen = onOpen,
            )
        } else {
            // Dạng ghim tròn 34dp (bọc trong vùng chạm >= 48dp); quán yêu thích là ghim trái tim đỏ
            Surface(
                onClick = onClick,
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = when {
                    isFav -> LoveRed
                    selected -> c.primary
                    else -> c.surfaceContainerLowest
                },
                border = BorderStroke(
                    width = if (selected) 2.5.dp else 1.8.dp,
                    color = when {
                        selected -> c.primary
                        isFav -> Color.White
                        else -> c.primary
                    },
                ),
                shadowElevation = if (selected) 6.dp else 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isFav) Icons.Filled.Favorite else RestaurantIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = when {
                            isFav || selected -> Color.White
                            else -> c.primary
                        },
                    )
                }
            }
        }
    }
}

/**
 * Popup tuỳ chỉnh của quán đang chọn trên bản đồ:
 * - Dải màu nhấn trên đỉnh + ảnh đại diện bo góc kèm huy hiệu sao đánh giá nổi
 * - Huy hiệu trạng thái mở cửa, khoảng cách (m/km) và địa chỉ có biểu tượng ghim
 * - Chân thẻ tách biệt với giờ mở cửa / SĐT và nút hành động chính chuyển sắc
 * - Đuôi nhọn liền khối chỉ vào tâm điểm neo toạ độ thực trên bản đồ
 */
@Composable
private fun StoreMapPopupCard(
    store: Store,
    isFav: Boolean,
    distance: Double?,
    onOpen: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val saved = Saved("store", store.id, store.name, store.images.firstOrNull(), store.address)
    val accentColor = if (isFav) LoveRed else c.primary
    val borderStrokeColor = if (isFav) LoveRed.copy(alpha = 0.65f) else c.primary.copy(alpha = 0.55f)
    val cardShape = RoundedCornerShape(22.dp)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onOpen,
            modifier = Modifier.width(320.dp.scaled),
            shape = cardShape,
            color = c.surfaceContainerLowest,
            border = BorderStroke(1.5.dp, borderStrokeColor),
            shadowElevation = 14.dp,
        ) {
            Column(
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = 180f,
                    ),
                ),
            ) {
                // Dải màu nhấn mảnh phía trên đầu popup
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                if (isFav) {
                                    listOf(LoveRed, LoveRed.copy(alpha = 0.65f))
                                } else {
                                    listOf(c.primary, lerp(c.primary, c.inversePrimary, 0.45f))
                                },
                            ),
                        ),
                )

                // Phần thân: ảnh lớn có gắn sao đánh giá + cột thông tin quán + nút yêu thích
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 11.dp, end = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier
                            .size(78.dp.scaled)
                            .clip(RoundedCornerShape(15.dp))
                            .border(1.dp, c.outlineVariant, RoundedCornerShape(15.dp)),
                    ) {
                        NetImage(
                            store.images.firstOrNull(),
                            Modifier.fillMaxSize(),
                        )
                        // Phủ mờ đáy ảnh để huy hiệu điểm đánh giá luôn nổi rõ
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(30.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                    ),
                                ),
                        )
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = Color(0xFFFFB800),
                            )
                            Text(
                                text = if (store.ratingCount > 0) {
                                    "${formatRating(store.rating)} (${store.ratingCount})"
                                } else {
                                    "Mới"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                        if (store.images.size > 1) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.58f),
                            ) {
                                Text(
                                    text = "${store.images.size} ảnh",
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = store.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape,
                                color = if (isFav) LoveRed.copy(alpha = 0.14f) else c.surfaceContainerHigh,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FavoriteButton(saved)
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            OpenBadge(store)
                            if (distance != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = c.secondaryContainer,
                                    contentColor = c.onSecondaryContainer,
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Place,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = c.primary,
                                        )
                                        Text(
                                            text = formatDistance(distance),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Filled.Place,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = c.onSurfaceVariant,
                            )
                            Text(
                                text = store.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.65f))

                // Chân popup: tóm tắt giờ mở cửa / SĐT + nút chuyển sắc "Xem quán"
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(c.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = store.phone?.takeIf { it.isNotBlank() }?.let { "SĐT: $it" }
                            ?: "Giờ mở: ${store.openTime} – ${store.closeTime}",
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(c.primary, lerp(c.primary, c.inversePrimary, 0.28f)),
                                ),
                            )
                            .padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Xem quán",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.onPrimary,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = c.onPrimary,
                        )
                    }
                }
            }
        }

        // Đuôi nhọn liền khối chỉ xuống điểm toạ độ + chấm tâm ghim
        val tailFill = c.surfaceContainerLow
        Canvas(Modifier.size(width = 22.dp, height = 10.dp)) {
            val fillPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(fillPath, tailFill)
            val edgePath = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width / 2f, size.height)
                lineTo(size.width, 0f)
            }
            drawPath(
                path = edgePath,
                color = borderStrokeColor,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Canvas(Modifier.size(10.dp)) {
            drawCircle(color = accentColor.copy(alpha = 0.28f), radius = size.minDimension / 2f)
            drawCircle(color = Color.White, radius = 3.8.dp.toPx())
            drawCircle(color = accentColor, radius = 2.6.dp.toPx())
        }
    }
}

/** Thẻ mời bật vị trí lần đầu mở Bản đồ */
@Composable
private fun ExploreInviteCard(onEnable: () -> Unit, onLater: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.surfaceContainerLowest,
        border = BorderStroke(1.dp, c.outlineVariant),
    ) {
        Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = c.primaryContainer) {
                    Icon(MyLocationIcon, null, Modifier.padding(8.dp).size(20.dp), tint = c.onPrimaryContainer)
                }
                Text(
                    "Khám phá bản đồ quanh bạn",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                "Bật vị trí để thấy bạn đang ở đâu và mở dần bản đồ những nơi bạn đã đến. Dữ liệu chỉ lưu trên máy này.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onLater) { Text("Để sau") }
                Button(onClick = onEnable, shape = RoundedCornerShape(12.dp)) { Text("Bật") }
            }
        }
    }
}
