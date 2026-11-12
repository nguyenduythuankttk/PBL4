package com.pbl4.food

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Local.init(applicationContext)
        enableEdgeToEdge()
        setContent { AppTheme { App() } }
        if (savedInstanceState == null) handleOAuth(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuth(intent)
    }

    /** pbl4food://oauth?code=... từ trình duyệt sau khi đăng nhập Google/Facebook */
    private fun handleOAuth(intent: Intent?) {
        val uri = intent?.data?.takeIf { it.scheme == "pbl4food" && it.host == "oauth" } ?: return
        Local.finishOAuth(uri.getQueryParameter("code"), uri.getQueryParameter("error"))
    }
}

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Khám phá", Icons.Filled.Home),
    Tab("map", "Bản đồ", MapIcon),
    Tab("posts", "Cộng đồng", ForumIcon),
    Tab("account", "Tài khoản", Icons.Filled.Person),
)

/**
 * Điều hướng bằng một back stack chuỗi route ("store/5", "food/3", "search/phở"...).
 * Mỗi mục giữ trạng thái riêng (vị trí cuộn, ô nhập) nhờ SaveableStateHolder.
 */
class Nav(private val stack: SnapshotStateList<String>, private val holder: SaveableStateHolder) {
    val current get() = stack.last()
    val root get() = stack.first().substringBefore('/')
    val depth get() = stack.size
    /** Khoá state theo phiên đăng nhập: đổi tài khoản thì không dùng lại state cũ */
    fun key(i: Int = stack.lastIndex) = "${Local.sessionGeneration}:$i:${stack[i]}"

    fun go(route: String) {
        stack.add(route)
    }

    fun back() {
        if (stack.size == 1) return tab("home")
        holder.removeState(key())
        stack.removeAt(stack.lastIndex)
    }

    /** Thay màn hiện tại (vd tạo quán xong thì sang trang quán vừa tạo) */
    fun replace(route: String) {
        holder.removeState(key())
        stack[stack.lastIndex] = route
    }

    fun tab(route: String) {
        // giữ trạng thái màn gốc của tab (vị trí cuộn), bỏ các màn chi tiết phía trên
        for (i in 1 until stack.size) holder.removeState(key(i))
        if ('/' in stack.first()) holder.removeState(key(0))
        stack.clear()
        stack.add(route)
    }
}

@Composable
private fun App() {
    val stack = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) {
        mutableStateListOf("home")
    }
    val holder = rememberSaveableStateHolder()
    val nav = remember(stack, holder) { Nav(stack, holder) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Local.sessionGeneration) { Local.refresh() }
    LaunchedEffect(Local.message) {
        Local.message?.let { snackbar.showSnackbar(it); Local.dismissMessage() }
    }

    BackHandler(enabled = nav.depth > 1 || nav.current != "home") { nav.back() }

    // Android 17+ chặn app gọi IP nội bộ nếu thiếu quyền mạng nội bộ (backend dev ở 10.0.2.2 / 192.168.x.x).
    // Cấp quyền xong thì dựng lại màn hiện tại để tải lại dữ liệu.
    // Xong hộp thoại đó (cho phép, từ chối hay bấm Back) mới hỏi quyền vị trí để tự cập nhật vị trí theo GPS, chỉ hỏi 1 lần:
    // gộp chung 1 lần xin thì bấm Back ở hộp thoại đầu sẽ huỷ luôn phần vị trí.
    val context = LocalContext.current
    var reloads by remember { mutableIntStateOf(0) }
    var located by remember { mutableIntStateOf(0) }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (LOCATION_PERMISSIONS.any { result[it] == true }) located++
    }
    fun askLocation() {
        if (hasLocationPermission(context) || Local.locationAsked) return
        Local.markLocationAsked()
        location.launch(LOCATION_PERMISSIONS)
    }
    val localNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) reloads++
        askLocation()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 37 && isLocalNetworkUrl(BuildConfig.API_URL) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        ) {
            localNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            askLocation()
        }
    }
    AutoLocation(located)
    ObserveLocationUpdates(active = Local.exploreEnabled) { loc ->
        Local.recordExplored(loc.latitude, loc.longitude)
    }

    // Quét QR chia sẻ camera ESP32. Khách cũng quét được: giữ mã lại, đăng nhập xong mới gửi lên server
    // (POST /devices/join cần tài khoản, mã còn hạn 10 phút).
    var pendingCamera by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Local.sessionGeneration, pendingCamera) {
        val qr = pendingCamera ?: return@LaunchedEffect
        if (Local.session == null) return@LaunchedEffect
        pendingCamera = null
        try {
            Local.notify("Đã kết nối camera \"${Api.joinDevice(qr)}\".")
            nav.go("scans")
        } catch (e: ApiException) {
            Local.notify(e.message)
        }
    }
    // PHONE_CAMERA_TEST: chụp bằng app camera của máy (app không khai báo quyền CAMERA nên không phải xin),
    // ảnh ghi vào cache/camera qua FileProvider rồi gửi POST /scans như ảnh tải lên
    val photoFile = remember { File(context.cacheDir, "camera/scan.jpg") }
    val photoUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.files", photoFile) }
    var recognizing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (!ok || recognizing) return@rememberLauncherForActivityResult
        recognizing = true
        scope.launch {
            try { recognizePhoto(context, photoUri, nav) } finally { recognizing = false }
        }
    }
    val shootPhoto = {
        when {
            recognizing -> Unit
            Local.session == null -> {
                nav.go("login")
                Local.notify("Đăng nhập để nhận diện món nhé.")
            }
            else -> {
                photoFile.parentFile?.mkdirs()
                photoFile.delete() // app camera trả OK mà không ghi ảnh thì đọc lỗi, không gửi lại ảnh cũ
                try { takePhoto.launch(photoUri) } catch (_: ActivityNotFoundException) { Local.notify("Máy không có app camera.") }
            }
        }
    }
    val scanCamera = {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode ->
                val qr = barcode.rawValue.orEmpty()
                if (!qr.startsWith(DEVICE_QR)) return@addOnSuccessListener Local.notify("Đây không phải mã QR chia sẻ camera.")
                if (Local.session == null) {
                    nav.go("login")
                    Local.notify("Đăng nhập để kết nối camera nhé.")
                }
                pendingCamera = qr
            }
            .addOnFailureListener { Local.notify("Không mở được máy quét QR, kiểm tra Google Play services trên máy.") }
        Unit
    }

    val c = MaterialTheme.colorScheme
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                HorizontalDivider(color = c.outlineVariant)
                NavigationBar(
                    containerColor = c.surfaceContainerLow,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEachIndexed { i, t ->
                        if (i == tabs.size / 2) ScanButton(recognizing, if (PHONE_CAMERA_TEST) shootPhoto else scanCamera)
                        val selected = nav.root == t.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { if (nav.current != t.route) nav.tab(t.route) },
                            icon = { Icon(t.icon, null) },
                            label = {
                                // máy hẹp / chữ to: nhãn tự co cỡ chữ cho vừa 1 dòng thay vì xuống dòng làm lệch thanh điều hướng
                                Text(
                                    t.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = c.primaryContainer,
                                selectedIconColor = c.onPrimaryContainer,
                                selectedTextColor = c.primary,
                                unselectedIconColor = c.onSurfaceVariant,
                                unselectedTextColor = c.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            key(reloads, Local.sessionGeneration) {
                AnimatedContent(
                    targetState = nav.depth to nav.current,
                    transitionSpec = {
                        when {
                            targetState.first > initialState.first ->
                                (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(240)) { -it / 8 } + fadeOut(tween(180)))
                            targetState.first < initialState.first ->
                                (slideInHorizontally(tween(240)) { -it / 8 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(240)) { it / 5 } + fadeOut(tween(180)))
                            else ->
                                (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.98f)) togetherWith fadeOut(tween(150))
                        }
                    },
                    label = "screenTransition",
                ) { (depth, route) ->
                    holder.SaveableStateProvider("${Local.sessionGeneration}:${depth - 1}:$route") {
                        // màn rộng (máy gập, tablet, xoay ngang): nội dung căn giữa, không kéo giãn hết màn; Bản đồ vẫn tràn màn
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box((if (route == "map") Modifier else Modifier.widthIn(max = Frame.MaxContent)).fillMaxSize()) {
                                Screen(route, nav)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val DEVICE_QR = "pbl4://devices/join?code=" // server: device.qrPrefix

/**
 * false (luồng chính): nút giữa quét QR chia sẻ camera ESP32 -> camera chốt món từ video liên tục, kết quả về máy này.
 * true chỉ để thử model khi không có ESP32: nút giữa chụp 1 ảnh bằng camera điện thoại (trái yêu cầu "stream liên tục").
 */
const val PHONE_CAMERA_TEST = false

/**
 * Nút to ở giữa thanh điều hướng: quét QR kết nối camera ESP32 (màn quét của Google Play services),
 * hoặc PHONE_CAMERA_TEST thì chụp bằng app camera của máy. Cả hai đều không cần quyền camera.
 */
@Composable
private fun RowScope.ScanButton(busy: Boolean, onClick: () -> Unit) = Box(Modifier.weight(1f).align(Alignment.CenterVertically), Alignment.Center) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scanScale",
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = shape,
        color = Color.Transparent,
        modifier = Modifier.size(58.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(10.dp, shape, ambientColor = c.primary, spotColor = c.primary)
            .background(Brush.linearGradient(listOf(c.primary, lerp(c.primary, c.inversePrimary, 0.28f))), shape),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                busy -> CircularProgressIndicator(
                    Modifier.size(28.dp).semantics { contentDescription = "Đang nhận diện món" },
                    color = c.onPrimary, strokeWidth = 3.dp,
                )
                PHONE_CAMERA_TEST -> Icon(CameraIcon, "Chụp món để nhận diện", Modifier.size(32.dp), tint = c.onPrimary)
                else -> Icon(QrScanIcon, "Quét QR kết nối camera", Modifier.size(32.dp), tint = c.onPrimary)
            }
        }
    }
}

@Composable
private fun Screen(route: String, nav: Nav) {
    val name = route.substringBefore('/')
    val arg = route.substringAfter('/', "")
    when (name) {
        "home" -> HomeScreen(nav)
        "map" -> MapScreen(nav)
        "search" -> SearchScreen(nav, Uri.decode(arg))
        "favorites" -> FavoritesScreen(nav)
        "account" -> AccountScreen(nav)
        "profile" -> ProfileScreen(nav)
        "history" -> HistoryScreen(nav)
        "scans" -> ScansScreen(nav)
        "live" -> LiveCameraScreen(nav, arg.toLong())
        "suggest" -> SuggestStoreScreen(nav)
        "login" -> AuthScreen(nav, register = false)
        "register" -> AuthScreen(nav, register = true)
        "store" -> StoreScreen(nav, arg.toLong())
        "food" -> FoodScreen(nav, arg.toLong())
        "posts" -> PostsScreen(nav)
        "post" -> PostScreen(nav, arg)
        "newpost" -> NewPostScreen(nav)
    }
}
