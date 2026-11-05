package com.pbl4.food

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import vn.vietmap.vietmapsdk.Vietmap
import vn.vietmap.vietmapsdk.camera.CameraUpdateFactory
import vn.vietmap.vietmapsdk.geometry.LatLng
import vn.vietmap.vietmapsdk.maps.VietMapGL
import vn.vietmap.vietmapsdk.maps.VietMapGLOptions
import vn.vietmap.vietmapsdk.maps.MapView
import vn.vietmap.vietmapsdk.maps.Style
import vn.vietmap.vietmapsdk.style.layers.SymbolLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

// ================= vị trí thiết bị + địa chỉ =================

internal val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun hasLocationPermission(context: Context) = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

/**
 * Vị trí hiện tại qua LocationManager của hệ thống: có vị trí trong 2 phút gần đây thì dùng luôn,
 * không thì chờ vị trí mới; vẫn không có (vd trong nhà, mất GPS) thì dùng vị trí cũ nhất đã biết.
 */
@SuppressLint("MissingPermission") // gọi sau khi đã có quyền
internal suspend fun currentLocation(context: Context): Location? {
    val lm = context.getSystemService(LocationManager::class.java)
    val enabled = lm.getProviders(true)
    val last = enabled.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
    if (last != null && System.currentTimeMillis() - last.time < 2 * 60_000) return last
    val provider = listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { it in enabled } ?: return last
    val fresh = suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
    }
    return fresh ?: last
}

private val vietnamese = Locale.forLanguageTag("vi-VN")

// Key "Services" của Vietmap (search, reverse...), khác key Tilemap dùng cho bản đồ.
// ponytail: key nằm trong APK; Vietmap khuyên gọi qua backend, thêm API trung gian ở Server khi phát hành thật
private val VIETMAP_SERVICES = BuildConfig.VIETMAP_SERVICES_KEY

/** Một kết quả tìm địa chỉ; Vietmap search không kèm toạ độ nên chỉ tra khi người dùng chọn */
private class AddressHit(val label: String, val place: suspend () -> Place?)

/** GET JSON từ Vietmap; lỗi mạng hoặc hết hạn mức (423) thì trả null */
private suspend fun vietmap(path: String): Any? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = URL("https://maps.vietmap.vn/api/$path&apikey=$VIETMAP_SERVICES").openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) null else JSONTokener(conn.inputStream.bufferedReader().use { it.readText() }).nextValue()
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

/**
 * Tìm địa chỉ, ưu tiên kết quả gần ([nearLat], [nearLng]). Có key Services thì dùng Vietmap
 * (chạy cả trên máy không có Google), không thì dùng Geocoder của máy.
 */
@Suppress("DEPRECATION") // Geocoder bản callback chỉ có từ API 33; bản đồng bộ chạy trên IO dùng được cho mọi API
private suspend fun searchAddress(context: Context, query: String, nearLat: Double, nearLng: Double): List<AddressHit> {
    if (VIETMAP_SERVICES.isNotEmpty()) {
        val arr = vietmap("search/v3?text=${enc(query)}&focus=$nearLat,$nearLng") as? JSONArray ?: return emptyList()
        return List(arr.length()) { arr.getJSONObject(it) }.map { o ->
            val ref = o.getString("ref_id")
            AddressHit(o.optString("display")) {
                (vietmap("place/v3?refid=${enc(ref)}") as? JSONObject)
                    ?.let { Place(it.getDouble("lat"), it.getDouble("lng"), it.optString("display").ifEmpty { null }) }
            }
        }
    }
    return withContext(Dispatchers.IO) {
        runCatching {
            Geocoder(context, vietnamese).getFromLocationName(query, 5, 8.0, 102.0, 23.5, 110.0).orEmpty().map { a ->
                val p = Place(a.latitude, a.longitude, a.getAddressLine(0))
                AddressHit(p.address ?: "%.6f, %.6f".format(Locale.US, p.lat, p.lng)) { p }
            }
        }.getOrDefault(emptyList())
    }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String? {
    if (VIETMAP_SERVICES.isNotEmpty()) {
        return (vietmap("reverse/v3?lng=$lng&lat=$lat") as? JSONArray)?.optJSONObject(0)?.optString("display")?.ifEmpty { null }
    }
    return withContext(Dispatchers.IO) {
        runCatching { Geocoder(context, vietnamese).getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0) }.getOrNull()
    }
}

/**
 * Đang theo GPS và có quyền: lấy vị trí máy rồi đổi vị trí người dùng (kèm địa chỉ) khi shouldUseGpsFix cho phép.
 * Tắt định vị, chưa có quyền hay không lấy được vị trí thì giữ vị trí cũ, người dùng vẫn chọn tay được.
 */
private suspend fun updateFromGps(context: Context) {
    if (!Local.followGps || !hasLocationPermission(context)) return
    if (!LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java))) return
    val loc = currentLocation(context) ?: return
    val ageMs = (SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000
    fun wanted() = shouldUseGpsFix(Local.myPlace, Local.myPlaceFromGps, loc.latitude, loc.longitude, Local.followGps, ageMs)
    if (!wanted()) return
    val address = reverseGeocode(context, loc.latitude, loc.longitude)
    if (wanted()) Local.saveMyPlace(Place(loc.latitude, loc.longitude, address), fromGps = true) // vừa chọn tay trong lúc tra địa chỉ thì thôi
}

/** Mỗi lần app hiện lên (mở app, quay lại app) thì cập nhật vị trí theo GPS; [key] đổi (vd vừa cấp quyền) thì chạy lại ngay */
@Composable
fun AutoLocation(key: Any?) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, key) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { updateFromGps(context) }
    }
}

/**
 * Lắng nghe vị trí thiết bị (~10 giây / ~20 m) khi [active] = true và app đang ở foreground (STARTED..ON_STOP).
 * Tự gỡ listener ở ON_STOP hoặc khi composable rời cây; không dùng dịch vụ nền hay quyền vị trí nền.
 */
@SuppressLint("MissingPermission")
@Composable
internal fun ObserveLocationUpdates(active: Boolean, onLocation: (Location) -> Unit) {
    if (!active) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val callback by rememberUpdatedState(onLocation)
    DisposableEffect(context, lifecycle) {
        val lm = context.getSystemService(LocationManager::class.java)
        val listener = LocationListener { loc -> callback(loc) }
        var listening = false

        fun start() {
            if (listening || !hasLocationPermission(context) || !LocationManagerCompat.isLocationEnabled(lm)) return
            val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
            enabled.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
                ?.let(callback)
            val preferred = listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { it in enabled }
            val providers = if (preferred.isNotEmpty()) preferred.take(2) else enabled.take(1)
            providers.forEach { p ->
                runCatching {
                    lm.requestLocationUpdates(p, 10_000L, 20f, listener, Looper.getMainLooper())
                    listening = true
                }
            }
        }

        fun stop() {
            if (!listening) return
            runCatching { lm.removeUpdates(listener) }
            listening = false
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
        }
    }
}

internal val MyLocationIcon = icon(
    "MyLocation",
    "M12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4zM20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94L13,1h-2v2.06C6.83,3.52 3.52,6.83 3.06,11L1,11v2h2.06c0.46,4.17 3.77,7.48 7.94,7.94L11,23h2v-2.06c4.17,-0.46 7.48,-3.77 7.94,-7.94L23,13v-2h-2.06zM12,19c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
)

// ================= bản đồ Vietmap qua SDK Vietmap (bản sửa từ MapLibre) =================

internal val VIETMAP_KEY = BuildConfig.VIETMAP_API_KEY
// style raster (ảnh PNG): tile vector của Vietmap dùng định dạng riêng, MapLibre gốc không đọc được
internal const val VIETMAP_STYLE = "https://maps.vietmap.vn/api/maps/raster/styles.json?apikey="
// chưa có key Vietmap: dùng OpenFreeMap, miễn phí, không cần key
internal const val OPENFREEMAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
// style vector Vietmap: tile đã mã hoá, chỉ SDK Vietmap đọc được; địa điểm nằm riêng ở lớp "poi" nên ẩn được
internal const val VIETMAP_VECTOR_STYLE = "https://maps.vietmap.vn/maps/styles/tm/style.json?apikey="

internal fun mapStyleUrl() = if (VIETMAP_KEY.isEmpty()) OPENFREEMAP_STYLE else VIETMAP_STYLE + VIETMAP_KEY

/**
 * Nạp style bản đồ.
 * hidePoi (tab Bản đồ): style vector Vietmap, xoá mọi lớp địa điểm nền để chỉ còn quán của app.
 * Mặc định (màn chọn vị trí): giữ nguyên style mặc định của Vietmap với các icon bệnh viện, trường học... kích thước nhỏ mặc định.
 */
internal fun applyMapStyle(map: VietMapGL, hidePoi: Boolean = false) {
    val url = if (hidePoi && VIETMAP_KEY.isNotEmpty()) VIETMAP_VECTOR_STYLE + VIETMAP_KEY else mapStyleUrl()
    map.setStyle(Style.Builder().fromUri(url)) { style ->
        if (hidePoi) {
            // Bệnh viện, trường học, ngân hàng, bãi xe...: style Vietmap lẫn OpenFreeMap đều đặt ở lớp nguồn "poi"
            style.layers.filter { (it as? SymbolLayer)?.sourceLayer == "poi" }.forEach { style.removeLayer(it) }
        }
    }
}

/** MapView của SDK Vietmap trong Compose; chuyển vòng đời Activity xuống MapView */
@Composable
internal fun MapLibreView(modifier: Modifier, onReady: (VietMapGL) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = remember {
        Vietmap.getInstance(context)
        // TextureView: SurfaceView mặc định bị cửa sổ dialog che mất
        MapView(context, VietMapGLOptions.createFromAttributes(context).textureMode(true)).apply {
            onCreate(null)
            getMapAsync(onReady)
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    AndroidView({ view }, modifier)
}

// ================= màn chọn vị trí =================

/**
 * Chọn một điểm: dùng GPS ("Vị trí của tôi"), kéo bản đồ để ghim ở giữa, chạm lên bản đồ,
 * hoặc nhập địa chỉ để tìm. Trả về Place gồm lat/lng và địa chỉ (nếu tra được), fromGps = chọn đúng điểm "Vị trí của tôi".
 */
@Composable
fun LocationPicker(title: String, initial: Place?, onDismiss: () -> Unit, onPick: (place: Place, fromGps: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // chưa có điểm nào thì mở ở Hà Nội (giống placeholder toạ độ của web admin)
    val start = initial ?: Local.myPlace
    // điểm đang ghim ở giữa bản đồ
    var lat by remember { mutableDoubleStateOf(start?.lat ?: 21.028511) }
    var lng by remember { mutableDoubleStateOf(start?.lng ?: 105.804817) }
    var moving by remember { mutableStateOf(false) }
    var map by remember { mutableStateOf<VietMapGL?>(null) }
    var address by remember { mutableStateOf(start?.address) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressHit>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var fix by remember { mutableStateOf<Intent?>(null) }
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var gpsFix by remember { mutableStateOf<Location?>(null) } // điểm "Vị trí của tôi" lấy được gần nhất

    // cập nhật toạ độ ngay, kể cả khi bản đồ chưa tải được (vd thiếu key)
    fun moveTo(toLat: Double, toLng: Double) {
        lat = toLat
        lng = toLng
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(toLat, toLng), 16.0))
    }

    fun locate() {
        val lm = context.getSystemService(LocationManager::class.java)
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            message = "Định vị trên máy đang tắt. Bật vị trí rồi thử lại, hoặc chọn trên bản đồ."
            fix = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            return
        }
        locating = true
        message = null
        fix = null
        scope.launch {
            val loc = currentLocation(context)
            locating = false
            if (loc == null) {
                message = "Chưa lấy được vị trí. Thử lại hoặc chọn trên bản đồ."
            } else {
                gpsFix = loc
                moveTo(loc.latitude, loc.longitude)
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted = result.values.any { it }
        if (granted) {
            locate()
        } else {
            message = "Bạn chưa cho phép truy cập vị trí. Có thể chọn trên bản đồ hoặc nhập địa chỉ."
            fix = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        }
    }

    fun locateMe() = if (granted) locate() else permission.launch(LOCATION_PERMISSIONS)

    // chưa có điểm nào, hoặc chọn điểm mới (vd vị trí quán) mà chỉ có vị trí GPS tự lưu: xin quyền và lấy vị trí hiện tại luôn
    LaunchedEffect(Unit) { if (start == null || (initial == null && Local.myPlaceFromGps)) locateMe() }

    // tra địa chỉ của điểm giữa bản đồ khi bản đồ đứng yên
    LaunchedEffect(moving, lat, lng) {
        if (moving) return@LaunchedEffect
        delay(300)
        address = reverseGeocode(context, lat, lng)
    }

    fun search() {
        if (query.isBlank()) return
        if (VIETMAP_SERVICES.isEmpty() && !Geocoder.isPresent()) {
            message = "Máy không hỗ trợ tìm theo địa chỉ, hãy chọn trên bản đồ."
            return
        }
        searching = true
        scope.launch {
            results = searchAddress(context, query.trim(), lat, lng)
            searching = false
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // cửa sổ dialog có thanh hệ thống riêng: chỉnh màu icon cho hợp nền bản đồ
        val focusManager = LocalFocusManager.current // của cửa sổ dialog, để đóng bàn phím
        val view = LocalView.current
        val dark = isSystemInDarkTheme()
        LaunchedEffect(dark) {
            (view.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            MapLibreView(Modifier.fillMaxSize()) { m ->
                map = m
                m.uiSettings.isRotateGesturesEnabled = false
                m.uiSettings.isTiltGesturesEnabled = false
                // logo + ghi công bản đồ (bắt buộc hiển thị) đặt dưới ô tìm kiếm, tránh bị thẻ dưới che
                val px = { dp: Int -> (dp * context.resources.displayMetrics.density).toInt() }
                m.uiSettings.setLogoGravity(Gravity.TOP or Gravity.START)
                m.uiSettings.setLogoMargins(px(16), px(124), 0, 0)
                m.uiSettings.setAttributionGravity(Gravity.TOP or Gravity.END)
                m.uiSettings.setAttributionMargins(0, px(124), px(16), 0)
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), if (start != null) 16.0 else 12.0))
                applyMapStyle(m)
                m.addOnCameraMoveStartedListener { moving = true }
                m.addOnCameraIdleListener {
                    m.cameraPosition.target?.let {
                        lat = it.latitude
                        lng = it.longitude
                    }
                    moving = false
                }
                m.addOnMapClickListener {
                    moveTo(it.latitude, it.longitude)
                    true
                }
            }
            // ghim cố định giữa bản đồ, nhấc lên khi kéo bản đồ và nảy xuống khi dừng
            val pinOffset by animateDpAsState(
                if (moving) (-30).dp else (-20).dp,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "pinOffset",
            )
            val shadowSize by animateDpAsState(if (moving) 6.dp else 10.dp, label = "pinShadow")
            Box(
                Modifier.align(Alignment.Center).size(shadowSize).clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (moving) 0.2f else 0.35f)),
            )
            Icon(
                Icons.Filled.Place, null,
                Modifier.align(Alignment.Center).offset(y = pinOffset).size(44.dp),
                tint = LoveRed,
            )

            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(12.dp)) {
                Surface(shape = RoundedCornerShape(28.dp), shadowElevation = 4.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Đóng") }
                        TextField(
                            value = query,
                            onValueChange = {
                                query = it
                                results = null
                            },
                            modifier = Modifier.weight(1f),
                            // 1 dòng: máy hẹp thì chữ gợi ý xuống dòng làm ô tìm cao lên, che vùng logo bản đồ đặt sẵn
                            placeholder = { Text("Nhập địa chỉ, tên đường…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                search()
                            }),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                        if (searching) {
                            CircularProgressIndicator(Modifier.padding(end = 16.dp).size(20.dp), strokeWidth = 2.dp)
                        } else {
                            TextButton(onClick = {
                                focusManager.clearFocus()
                                search()
                            }, enabled = query.isNotBlank()) { Text("Tìm") }
                        }
                    }
                }
                results?.let { list ->
                    Surface(Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp) {
                        Column {
                            if (list.isEmpty()) {
                                Text("Không tìm thấy địa chỉ này. Thử ghi rõ hơn, ví dụ kèm quận/thành phố.", Modifier.padding(16.dp))
                            }
                            list.forEachIndexed { i, hit ->
                                if (i > 0) HorizontalDivider()
                                Text(
                                    hit.label,
                                    Modifier.fillMaxWidth().clickable {
                                        results = null
                                        focusManager.clearFocus()
                                        scope.launch {
                                            val p = hit.place()
                                            if (p == null) message = "Không lấy được vị trí của địa chỉ này, thử kết quả khác." else moveTo(p.lat, p.lng)
                                        }
                                    }.padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (moving) "Thả tay để chọn điểm ở giữa bản đồ" else address ?: "Chưa rõ địa chỉ của điểm này",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Toạ độ: %.6f, %.6f".format(Locale.US, lat, lng),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    message?.let {
                        Text(
                            it,
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    fix?.let { intent ->
                        TextButton(onClick = { runCatching { context.startActivity(intent) } }) { Text("Mở cài đặt") }
                    }
                    // đệm ngang 12dp thay vì 24dp: máy hẹp ~320dp vẫn đủ chỗ cho icon + "Vị trí của tôi" trên 1 dòng
                    val tight = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = ::locateMe, enabled = !locating, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f), contentPadding = tight) {
                            if (locating) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(MyLocationIcon, null, Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Vị trí của tôi")
                        }
                        Button(
                            onClick = {
                                // ghim còn ở điểm "Vị trí của tôi" (chưa kéo, chạm hay tìm sang chỗ khác) thì tính là chọn theo GPS
                                val fromGps = gpsFix?.let { samePoint(lat, lng, it.latitude, it.longitude) } == true
                                onPick(Place(lat, lng, address), fromGps)
                            },
                            enabled = !moving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = tight,
                        ) { Text("Chọn điểm này") }
                    }
                }
            }
        }
    }
}
