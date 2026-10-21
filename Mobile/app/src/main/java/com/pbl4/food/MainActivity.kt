package com.pbl4.food

import android.Manifest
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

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
    Tab("search", "Tìm kiếm", Icons.Filled.Search),
    Tab("favorites", "Yêu thích", Icons.Filled.Favorite),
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

    /** Thay màn hiện tại (vd chuyển qua lại đăng nhập / đăng ký) */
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
    val context = LocalContext.current
    var reloads by remember { mutableIntStateOf(0) }
    val localNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) reloads++ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 37 && isLocalNetworkUrl(BuildConfig.API_URL) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        ) {
            localNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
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

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    if (i == tabs.size / 2) ScanButton(scanCamera)
                    NavigationBarItem(
                        selected = nav.root == t.route,
                        onClick = { if (nav.current != t.route) nav.tab(t.route) },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            key(reloads, Local.sessionGeneration) { holder.SaveableStateProvider(nav.key()) { Screen(nav.current, nav) } }
        }
    }
}

private const val DEVICE_QR = "pbl4://devices/join?code=" // server: device.qrPrefix

/** Nút quét QR to ở giữa thanh điều hướng (màn quét do Google Play services cung cấp, không cần quyền camera) */
@Composable
private fun RowScope.ScanButton(onClick: () -> Unit) = Box(Modifier.weight(1f).align(Alignment.CenterVertically), Alignment.Center) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 6.dp,
        modifier = Modifier.size(60.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(QrScanIcon, "Quét QR kết nối camera", Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun Screen(route: String, nav: Nav) {
    val name = route.substringBefore('/')
    val arg = route.substringAfter('/', "")
    when (name) {
        "home" -> HomeScreen(nav)
        "search" -> SearchScreen(nav, Uri.decode(arg))
        "favorites" -> FavoritesScreen(nav)
        "account" -> AccountScreen(nav)
        "profile" -> ProfileScreen(nav)
        "history" -> HistoryScreen(nav)
        "scans" -> ScansScreen(nav)
        "suggest" -> SuggestStoreScreen(nav)
        "login" -> AuthScreen(nav, register = false)
        "register" -> AuthScreen(nav, register = true)
        "store" -> StoreScreen(nav, arg.toLong())
        "food" -> FoodScreen(nav, arg.toLong())
    }
}
