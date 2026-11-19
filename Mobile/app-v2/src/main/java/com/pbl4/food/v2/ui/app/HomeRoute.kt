package com.pbl4.food.v2.ui.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.CheckinItem
import com.pbl4.food.v2.data.LatLng
import com.pbl4.food.v2.data.LocationReader
import com.pbl4.food.v2.data.Store
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.home.HomeScreen
import com.pbl4.food.v2.ui.home.buildHome
import com.pbl4.food.v2.ui.home.hasVietmapKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Dữ liệu thô Trang chủ; đổi sang dữ liệu màn bằng buildHome (hàm thuần, có test). */
data class HomeLoadState(
    val stores: List<Store> = emptyList(),
    val checkins: List<CheckinItem> = emptyList(),
    val me: LatLng? = null,
    /** Đã thử đọc vị trí xong (có hay không): chỉ khi đó mới hiện câu nhắc bật vị trí, tránh nháy lúc đang đọc */
    val locateDone: Boolean = false,
)

/**
 * Trang chủ (A6, Q6 mục 1). Mỗi lần vào màn / quay lại app: đọc check-in (vệt); đọc GET /stores cho có ghim ngay,
 * rồi có vị trí thì thay bằng GET /stores/nearby (quán trong 5 km, gần trước). Lỗi mạng: giữ dữ liệu đang có.
 * Không tự bật hộp xin quyền vị trí: chưa có vị trí thì màn hiện câu nhắc + nút "Cho phép".
 */
class HomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(HomeLoadState())
    val state: StateFlow<HomeLoadState> = _state.asStateFlow()
    private var job: Job? = null

    fun refresh(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        job = viewModelScope.launch {
            launch { runCatching { AppGraph.checkins.list() }.onSuccess { c -> _state.update { it.copy(checkins = c) } } }
            if (_state.value.stores.isEmpty()) runCatching { AppGraph.stores.list() }.onSuccess { s -> _state.update { it.copy(stores = s) } }
            val me = runCatching { LocationReader.current(app) }.getOrNull() // chưa có quyền / tắt định vị: null
            _state.update { it.copy(me = me, locateDone = true) }
            // server cũ chưa có /stores/nearby không món (#45), chưa đăng nhập, không quán nào trong 5 km: giữ GET /stores
            if (me != null) runCatching { AppGraph.stores.nearby(me.latitude, me.longitude) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }?.let { s -> _state.update { it.copy(stores = s) } }
        }
    }
}

@Composable
internal fun HomeRoute(
    onMenu: () -> Unit,
    onNotifications: () -> Unit,
    onSearch: () -> Unit,
    onTab: (BumpTab) -> Unit,
    onStore: (Long) -> Unit,
    onNearby: () -> Unit,
    onCamera: () -> Unit,
) {
    val vm: HomeViewModel = viewModel()
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    // vào màn, và quay lại sau hộp xin quyền / màn cài đặt vị trí: đọc lại
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh(context) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val ui = remember(state) { buildHome(state.stores, state.checkins, state.me, locationMissing = state.locateDone && state.me == null) }
    HomeScreen(
        ui,
        onMenu = onMenu,
        onNotifications = onNotifications,
        onSearch = onSearch,
        onPin = { pin -> pin.storeId?.let(onStore) },
        onCart = onNearby, // spec 1.18: "Xe đẩy" mở Quán gần đây (Trang 8)
        onStore = { ui.nearestStoreId?.let(onStore) ?: onNearby() },
        onSelectTab = onTab,
        onCamera = onCamera,
        useVietmap = hasVietmapKey,
        onEnableLocation = {
            val lm = context.getSystemService(LocationManager::class.java)
            when {
                !LocationReader.hasPermission(context) ->
                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                lm != null && !LocationManagerCompat.isLocationEnabled(lm) ->
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                else -> vm.refresh(context) // có quyền, định vị đang bật mà chưa đọc được (trong nhà, hết 8 giây): đọc lại
            }
        },
    )
}
