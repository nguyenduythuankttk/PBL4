package com.pbl4.food.v2.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.Device
import com.pbl4.food.v2.data.ErrorMessages
import com.pbl4.food.v2.data.Food
import com.pbl4.food.v2.data.Scan
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Trạng thái Trang 4. App CHƯA xem trực tiếp được luồng ESP32 (ESP chỉ phát cho 1 bên: demo_web.py), nên Trang 4
 * hiện ảnh của scan mới nhất và đọc lại GET /scans mỗi [POLL_MS]. Có scan MỚI hơn lúc mở màn = camera + AI vừa chốt
 * món -> chuyển sang Trang 5 (recognized) hoặc Trang 7 (không nhận ra). Kèm GET /devices/:id/latest (mức 2): máy quét
 * bấm "Quét" mà hết giờ không chốt được -> Trang 7 "Chưa rõ".
 */
data class LiveUiState(
    val loading: Boolean = true,
    val errorRes: Int? = null,
    /** Tài khoản chưa có camera nào (chưa tạo, chưa tham gia) */
    val noCamera: Boolean = false,
    val camera: Device? = null,
    val latestImageUrl: String? = null,
    val paused: Boolean = false,
)

class LiveScanViewModel : ViewModel() {
    private val _state = MutableStateFlow(LiveUiState())
    val state: StateFlow<LiveUiState> = _state.asStateFlow()

    fun togglePause() = _state.update { it.copy(paused = !it.paused) }

    /** Vào màn: luôn đang quét (trước đây tạm dừng lần trước vẫn giữ khi mở lại Trang 4). */
    fun resume() = _state.update { it.copy(paused = false) }

    /**
     * Vòng đọc scan, chạy trong LaunchedEffect của Trang 4 (rời màn = tự dừng). Gọi [onNewScan] đúng 1 lần
     * khi có scan mới hơn lúc bắt đầu theo dõi, rồi thoát.
     */
    suspend fun watch(onNewScan: (Scan) -> Unit) {
        var baseline: Long? = null
        // lượt bấm "Quét" làm mốc theo từng camera (GET /devices/:id/latest); chưa có key = chưa đọc lần nào
        val pressBaseline = mutableMapOf<Long, String?>()
        var threshold = DEFAULT_THRESHOLD
        var round = 0
        var devices = emptyList<Device>()
        while (true) {
            if (!_state.value.paused) {
                try {
                    // danh sách camera đổi chậm: đọc lúc đầu và mỗi ~30 giây (cập nhật chấm "đang kết nối")
                    if (round % 15 == 0) devices = AppGraph.devices.list()
                    // GET /scans vẫn giữ: luồng stream (demo_web.py -> /devices/recognitions) không bấm nút "Quét",
                    // GET /devices/:id/latest khi đó luôn "idle" -> chỉ /scans thấy được scan mới
                    val latest = AppGraph.scans.latest()
                    latest?.let { threshold = it.threshold }
                    if (baseline == null) {
                        baseline = latest?.id ?: 0L
                    } else if (latest != null && latest.id > baseline) {
                        _state.update { it.copy(latestImageUrl = latest.imageUrl ?: it.latestImageUrl) }
                        onNewScan(latest)
                        return
                    }
                    // camera hiện trên thẻ: camera của scan mới nhất, không có thì camera đầu tiên của tài khoản
                    val camera = devices.find { it.id == latest?.deviceId } ?: devices.firstOrNull()
                    // mức 2: máy quét bấm "Quét" -> hết giờ không chốt = not_recognized -> Trang 7 "Chưa rõ".
                    // Server cũ chưa có API / lỗi mạng thì bỏ qua, vẫn chạy theo /scans như trên.
                    if (camera != null) {
                        val press = runCatching { AppGraph.scans.deviceLatest(camera.id) }.getOrNull()
                        if (press != null) {
                            if (camera.id !in pressBaseline) {
                                pressBaseline[camera.id] = press.baseline()
                            } else if (press.isNewOutcome(pressBaseline[camera.id])) {
                                val scan = press.scan
                                    // server không trả độ tin cậy khi không chốt được -> Trang 7 hiện thanh trống
                                    ?: Scan(0, camera.id, null, emptyList(), false, threshold, null, null, source = "Device")
                                _state.update { it.copy(latestImageUrl = scan.imageUrl ?: it.latestImageUrl) }
                                onNewScan(scan)
                                return
                            }
                        }
                    }
                    _state.update { s ->
                        s.copy(
                            loading = false,
                            errorRes = null,
                            noCamera = devices.isEmpty(),
                            camera = camera,
                            latestImageUrl = latest?.imageUrl ?: s.latestImageUrl,
                        )
                    }
                } catch (e: Exception) {
                    _state.update { it.copy(loading = false, errorRes = ErrorMessages.of(e)) }
                }
            }
            round++
            delay(POLL_MS)
        }
    }

    companion object {
        const val POLL_MS = 2_000L
        /** Ngưỡng khi chưa đọc được scan nào (server mặc định AI_MIN_CONFIDENCE = 0,6) */
        const val DEFAULT_THRESHOLD = 0.6f
    }
}

/** Trạng thái Trang 6: đang tải / lỗi / có món. */
data class FoodUiState(val loading: Boolean = true, val errorRes: Int? = null, val food: Food? = null, val isSaved: Boolean = false)

class FoodDetailViewModel : ViewModel() {
    private val _state = MutableStateFlow(FoodUiState())
    val state: StateFlow<FoodUiState> = _state.asStateFlow()
    private var loadedId: Long? = null
    private var job: Job? = null

    /** [lang] = ngôn ngữ nội dung chọn ở hàng VI / EN / JA (A7): đổi thì gọi lại API với ?lang=. */
    fun load(foodId: Long, lang: String? = null, force: Boolean = false) {
        // vào lại món đã mở (ViewModel sống theo Activity) hoặc đổi ngôn ngữ nội dung: giữ món đang hiện, đọc lại ngầm
        val silent = !force && loadedId == foodId && _state.value.food != null
        loadedId = foodId
        if (!silent) _state.value = FoodUiState(loading = true)
        val old = _state.value
        job?.cancel() // bấm VI -> EN -> JA nhanh: chỉ giữ lần gọi cuối, không để bản cũ về sau đè bản mới
        job = viewModelScope.launch {
            try {
                val saved = async { runCatching { AppGraph.favorites.isFood(foodId) }.getOrDefault(old.isSaved) }
                _state.value = FoodUiState(loading = false, food = AppGraph.foods.get(foodId, lang), isSaved = saved.await())
            } catch (e: Exception) {
                if (!silent) _state.value = FoodUiState(loading = false, errorRes = ErrorMessages.of(e))
            }
        }
    }

    /** Tim lưu món (API /users/me/favorites/foods): đổi ngay trên màn, lỗi thì trả về như cũ. */
    fun toggleSave() {
        val food = _state.value.food ?: return
        val target = !_state.value.isSaved
        _state.update { it.copy(isSaved = target) }
        viewModelScope.launch {
            try {
                AppGraph.favorites.setFood(food.id, target)
            } catch (e: Exception) {
                _state.update { it.copy(isSaved = !target) }
            }
        }
    }
}
