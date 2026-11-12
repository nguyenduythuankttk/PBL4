package com.pbl4.food.v2.ui.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.Scan
import com.pbl4.food.v2.ui.common.RemoteImage
import com.pbl4.food.v2.ui.common.StatusScreen
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.ContentLang
import com.pbl4.food.v2.ui.detail.FoodDetailScreen
import com.pbl4.food.v2.ui.detail.FoodDetailUiState
import com.pbl4.food.v2.ui.home.HomeScreen
import com.pbl4.food.v2.ui.home.PreviewHome
import com.pbl4.food.v2.ui.login.LoginScreen
import com.pbl4.food.v2.ui.login.LoginViewModel
import com.pbl4.food.v2.ui.result.ResultScreen
import com.pbl4.food.v2.ui.result.ResultUiState
import com.pbl4.food.v2.ui.scan.ScanScreen
import com.pbl4.food.v2.ui.scan.ScanUiState
import com.pbl4.food.v2.ui.unknown.UnknownScreen
import com.pbl4.food.v2.ui.unknown.UnknownUiState
import kotlinx.coroutines.launch

/** Các màn trong luồng demo. Điều hướng tự viết (chưa dùng thư viện): 1 ngăn xếp màn, nút back bỏ màn trên cùng. */
sealed interface Route {
    data object Scan : Route
    data class Result(val scan: com.pbl4.food.v2.data.Scan) : Route
    data class Unknown(val scan: com.pbl4.food.v2.data.Scan) : Route
    data class Detail(val foodId: Long) : Route
    data object Home : Route
}

/**
 * Gốc của app (luồng demo khi bảo vệ): đăng nhập -> Trang 4 Nhận diện (đọc scan mới nhất) -> camera chốt món ->
 * Trang 5 Kết quả (recognized) hoặc Trang 7 Chưa rõ -> "Chi tiết" -> Trang 6 (GET /foods/:id).
 * Tab nhà: Home (bản đồ giữ chỗ, dữ liệu giả). Menu ở Home = đăng xuất (tạm, chưa có hộp xác nhận).
 */
@Composable
fun BumpAppRoot() {
    LocalNetworkPermission()
    val session by AppGraph.auth.session.collectAsStateWithLifecycle()
    if (session == null) {
        val vm: LoginViewModel = viewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        LoginScreen(state, AppGraph.apiUrl, vm::login)
        return
    }

    val stack = remember { mutableStateListOf<Route>(Route.Scan) }
    val scope = rememberCoroutineScope()
    fun push(route: Route) = stack.add(route)
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun resetTo(route: Route) { stack.clear(); stack.add(route) }
    val onTab: (BumpTab) -> Unit = { tab ->
        when (tab) {
            BumpTab.Home -> resetTo(Route.Home)
            BumpTab.Explore -> resetTo(Route.Scan)
            else -> Unit // Trò chuyện, Thông báo, Hồ sơ: chưa làm
        }
    }
    BackHandler(enabled = stack.size > 1) { pop() }

    when (val route = stack.last()) {
        Route.Scan -> LiveScanRoute(onBack = { resetTo(Route.Home) }, onTab = onTab) { scan ->
            push(if (scan.recognized && scan.results.isNotEmpty()) Route.Result(scan) else Route.Unknown(scan))
        }

        is Route.Result -> {
            val scan = route.scan
            ResultScreen(
                ResultUiState(scan.id, scan.results),
                onBack = ::pop,
                onDetails = { scan.results.firstOrNull()?.let { push(Route.Detail(it.foodId)) } },
                onShowStores = {}, // Trang 8 chưa làm
                onNotifications = {},
                onSelectTab = onTab,
            )
        }

        is Route.Unknown -> {
            val scan = route.scan
            UnknownScreen(
                UnknownUiState(confidence = scan.results.firstOrNull()?.confidence ?: 0f, threshold = scan.threshold),
                onBack = ::pop,
                onNotifications = {},
                onRescan = ::pop, // về Trang 4, chờ lần chốt tiếp theo
                onFixDish = {}, // hộp chọn đúng món: chờ mockup (spec 1.13)
            )
        }

        is Route.Detail -> FoodDetailRoute(route.foodId, onBack = ::pop, onTab = onTab)

        Route.Home -> HomeScreen(
            PreviewHome, // TODO(map): dữ liệu giả, chưa có API quán / check-in / Vietmap
            onMenu = { scope.launch { AppGraph.auth.logout() } },
            onNotifications = {},
            onSearch = {},
            onPin = {},
            onCart = {},
            onStore = {},
            onSelectTab = onTab,
        )
    }
}

@Composable
private fun LiveScanRoute(onBack: () -> Unit, onTab: (BumpTab) -> Unit, onNewScan: (Scan) -> Unit) {
    val vm: LiveScanViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.watch(onNewScan) }
    val title = stringResource(R.string.scan_title)
    when {
        state.loading -> StatusScreen(title, null, loading = true, onBack = onBack, selectedTab = BumpTab.Explore, onSelectTab = onTab)
        state.errorRes != null && state.camera == null ->
            StatusScreen(title, stringResource(state.errorRes!!), onBack = onBack, selectedTab = BumpTab.Explore, onSelectTab = onTab)
        state.noCamera -> StatusScreen(title, stringResource(R.string.scan_no_camera), onBack = onBack, selectedTab = BumpTab.Explore, onSelectTab = onTab)
        else -> {
            val camera = state.camera
            val image = state.latestImageUrl
            ScanScreen(
                ScanUiState(
                    cameraName = camera?.name ?: "",
                    cameraOnline = camera?.isOnline(System.currentTimeMillis()) == true && state.errorRes == null,
                    topLabel = null, // chỉ biết món khi đã chốt (luồng stream) -> lúc đó chuyển sang Trang 5
                    topConfidence = 0f,
                    confirmedFrames = 0,
                    scanning = !state.paused,
                ),
                onBack = onBack,
                onNotifications = {},
                onToggleScan = vm::togglePause,
                onPickCamera = {}, // chọn camera khác: chờ mockup
                onSelectTab = onTab,
                cameraImage = image?.let { url -> { RemoteImage(url, null, Modifier.fillMaxSize()) } },
            )
        }
    }
}

@Composable
private fun FoodDetailRoute(foodId: Long, onBack: () -> Unit, onTab: (BumpTab) -> Unit) {
    val vm: FoodDetailViewModel = viewModel(key = "food-$foodId")
    LaunchedEffect(foodId) { vm.load(foodId) }
    val state by vm.state.collectAsStateWithLifecycle()
    var lang by rememberSaveable { mutableStateOf(ContentLang.VI) }
    var saved by rememberSaveable { mutableStateOf(false) } // TODO(api): yêu thích chưa nối /users/me/favorites
    val title = stringResource(R.string.detail_title)
    val food = state.food
    when {
        food != null -> FoodDetailScreen(
            FoodDetailUiState(
                foodId = food.id,
                name = food.name,
                lang = ContentLang.VI, // API chưa có bản dịch: luôn trả tiếng Việt
                description = food.description,
                ingredients = emptyList(), // Cần backend: thành phần
                allergens = emptyList(), // Cần backend: dị ứng -> dải "Chưa có thông tin dị ứng"
                isSaved = saved,
                requestedLang = lang,
            ),
            onBack = onBack,
            onToggleSave = { saved = !saved },
            onSelectLang = { lang = it },
            onFindStores = {}, // Trang 8 chưa làm
            onSelectTab = onTab,
        )
        state.loading -> StatusScreen(title, null, loading = true, onBack = onBack)
        else -> StatusScreen(title, state.errorRes?.let { stringResource(it) }, onBack = onBack, onRetry = { vm.load(foodId, force = true) })
    }
}

/** Android 17+ (API 37): gọi IP trong mạng LAN cần quyền ACCESS_LOCAL_NETWORK, xin 1 lần khi mở app. */
@Composable
private fun LocalNetworkPermission() {
    if (Build.VERSION.SDK_INT < 37) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}
