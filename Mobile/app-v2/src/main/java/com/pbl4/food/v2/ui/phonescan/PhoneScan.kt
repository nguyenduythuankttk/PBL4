package com.pbl4.food.v2.ui.phonescan

import androidx.camera.lifecycle.awaitInstance
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.ui.components.Candidate
import com.pbl4.food.v2.data.CheckinMethod
import com.pbl4.food.v2.data.CheckinRequest
import com.pbl4.food.v2.data.ErrorMessages
import com.pbl4.food.v2.data.LocationReader
import com.pbl4.food.v2.data.NearbyStoreHit
import com.pbl4.food.v2.data.Scan
import com.pbl4.food.v2.data.SessionStatus
import com.pbl4.food.v2.ui.checkin.CheckinMoment
import com.pbl4.food.v2.ui.checkin.StoreAskDialog
import com.pbl4.food.v2.ui.common.StatusScreen
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.EmptyState
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.scan.ScanScreen
import com.pbl4.food.v2.ui.scan.ScanUiState
import com.pbl4.food.v2.ui.theme.BumpTheme
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/** Trạng thái màn quét bằng điện thoại. Số khung chốt, đồng hồ lấy từ server (`confirm_frames`, `timeout_s`), không ghi cứng. */
@Immutable
data class PhoneScanUiState(
    val status: SessionStatus = SessionStatus.Idle,
    val streak: Int = 0,
    val confirmFrames: Int = 5,
    val topName: String? = null,
    val topConfidence: Float = 0f,
    val threshold: Float = 0.6f,
    val secondsLeft: Int? = null,
    val errorRes: Int? = null,
    /** Đã chốt: lượt quét lưu ở server (`source: "Phone"`) */
    val scan: Scan? = null,
    /** Quán gần có bán món vừa chốt -> hỏi "Có phải quán X?" */
    val ask: List<NearbyStoreHit> = emptyList(),
    /** Check-in lần đầu thành công -> khoảnh khắc đóng dấu với tên quán này */
    val momentStore: String? = null,
    /** Đã xong mọi bước sau khi chốt -> sang Trang 5 */
    val finished: Boolean = false,
    val messageRes: Int? = null,
)

/**
 * Luồng phụ (HOP-DONG-API mục 2, spec 1.18): mở phiên -> chụp 1 khung mỗi 1/fps giây, gửi lên -> server chốt
 * (`confirmed`) hoặc hết giờ (`not_recognized`). Dừng gửi ngay khi có kết quả. Chốt xong: tìm quán gần có bán món
 * (100 m) -> hỏi "Có phải quán X?" -> check-in `method: "scan"` -> khoảnh khắc đóng dấu (lần đầu) -> Trang 5.
 */
class PhoneScanViewModel : ViewModel() {
    private val _state = MutableStateFlow(PhoneScanUiState())
    val state: StateFlow<PhoneScanUiState> = _state.asStateFlow()
    private var job: Job? = null
    private var location: Pair<Double, Double>? = null

    fun start(capture: suspend () -> ByteArray?) {
        job?.cancel()
        _state.value = PhoneScanUiState(status = SessionStatus.Scanning)
        job = viewModelScope.launch {
            val session = try {
                AppGraph.scanSessions.open()
            } catch (e: Exception) {
                _state.value = PhoneScanUiState(errorRes = ErrorMessages.of(e)); return@launch
            }
            _state.update { it.copy(confirmFrames = session.confirmFrames, threshold = session.threshold, secondsLeft = session.timeoutS) }
            val started = System.currentTimeMillis()
            val period = 1000L / session.fps.coerceIn(1, 10)
            while (isActive) {
                val t0 = System.currentTimeMillis()
                val jpeg = capture()
                // bản thật: khung lỗi thì bỏ qua; bản giả: gửi ảnh rỗng vẫn được
                if (jpeg == null && !AppGraph.fakeApi) { delay(period); continue }
                val r = try {
                    AppGraph.scanSessions.sendFrame(session.sessionId, jpeg ?: ByteArray(0))
                } catch (e: Exception) {
                    _state.update { it.copy(status = SessionStatus.Idle, errorRes = ErrorMessages.of(e)) }; return@launch
                }
                val left = (session.timeoutS - ((System.currentTimeMillis() - started) / 1000).toInt()).coerceAtLeast(0)
                _state.update {
                    it.copy(status = r.status, streak = r.streak, topName = r.top?.foodName, topConfidence = r.top?.confidence ?: 0f, secondsLeft = left)
                }
                when (r.status) {
                    SessionStatus.Confirmed -> { r.scan?.let { onConfirmed(it) }; return@launch } // dừng gửi ngay
                    SessionStatus.NotRecognized -> return@launch
                    else -> delay((period - (System.currentTimeMillis() - t0)).coerceAtLeast(0))
                }
            }
        }
    }

    fun setLocation(lat: Double?, lng: Double?) {
        location = if (lat != null && lng != null) lat to lng else null
    }

    private suspend fun onConfirmed(scan: Scan) {
        _state.update { it.copy(scan = scan) }
        val food = scan.results.firstOrNull()?.foodId
        val hits = if (food == null) emptyList() else runCatching {
            AppGraph.checkins.nearby(location?.first, location?.second, food)
        }.getOrDefault(emptyList())
        // không có quán gần: chỉ đóng dấu sticker (lượt quét đã lưu ở server) -> Trang 5
        _state.update { if (hits.isEmpty()) it.copy(finished = true) else it.copy(ask = hits) }
    }

    fun answer(store: NearbyStoreHit?) {
        val scan = _state.value.scan ?: return
        _state.update { it.copy(ask = emptyList()) }
        if (store == null) { _state.update { it.copy(finished = true) }; return }
        viewModelScope.launch {
            try {
                val r = AppGraph.checkins.checkin(
                    CheckinRequest(store.storeId, CheckinMethod.Scan, scanId = scan.id, latitude = location?.first, longitude = location?.second),
                )
                _state.update {
                    if (r.firstTime) it.copy(momentStore = store.name)
                    else it.copy(finished = true, messageRes = R.string.checkin_already)
                }
            } catch (e: Exception) {
                _state.update { it.copy(finished = true, messageRes = ErrorMessages.of(e)) }
            }
        }
    }

    fun momentDone() = _state.update { it.copy(momentStore = null, finished = true) }

    fun consumeMessage() = _state.update { it.copy(messageRes = null) }

    fun stop() {
        job?.cancel()
        _state.update { it.copy(status = SessionStatus.Idle) }
    }
}

/**
 * Màn "Quét món" bằng camera điện thoại: bố cục Trang 4 (khung ngắm, 5 ô xác nhận, thẻ camera, nút dừng) với hình camera
 * thật (CameraX). Bấm thẻ camera -> [onUseKiosk] (camera ESP32, Trang 4). Từ chối quyền camera -> màn giải thích + nút
 * mở Cài đặt, không crash. Chốt món -> [onResult]; hết giờ -> [onNotRecognized] (Trang 7).
 */
@Composable
fun PhoneScanRoute(
    onBack: () -> Unit,
    onTab: (BumpTab) -> Unit,
    onUseKiosk: () -> Unit,
    onResult: (Scan) -> Unit,
    onNotRecognized: (Scan) -> Unit,
    onMessage: (Int) -> Unit,
) {
    val context = LocalContext.current
    val vm: PhoneScanViewModel = viewModel()
    val s by vm.state.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(hasCamera(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    LaunchedEffect(Unit) {
        if (!granted && !asked) ask.launch(Manifest.permission.CAMERA)
        // vị trí cho hộp "Có phải quán X?" (đọc 1 lần; bản giả không cần)
        if (!AppGraph.fakeApi) LocationReader.current(context)?.let { vm.setLocation(it.latitude, it.longitude) }
    }
    LaunchedEffect(s.finished) { if (s.finished) s.scan?.let(onResult) }
    LaunchedEffect(s.status) {
        if (s.status == SessionStatus.NotRecognized) {
            onNotRecognized(Scan(0, null, null, listOfNotNull(s.topName?.let { Candidate(name = it, confidence = s.topConfidence, foodId = 0) }), false, s.threshold, null, null))
        }
    }
    LaunchedEffect(s.messageRes) { s.messageRes?.let { onMessage(it); vm.consumeMessage() } }

    if (!granted) {
        CameraDenied(onBack, onTab, onRetry = { if (asked) openAppSettings(context) else ask.launch(Manifest.permission.CAMERA) })
        return
    }
    PhoneScanScreen(
        s,
        onBack = onBack,
        onTab = onTab,
        onUseKiosk = onUseKiosk,
        onToggle = { capture -> if (s.status == SessionStatus.Scanning) vm.stop() else vm.start(capture) },
        onStartAuto = { capture -> vm.start(capture) },
    )
    if (s.ask.isNotEmpty()) StoreAskDialog(s.ask, onPick = { vm.answer(it) }, onDismiss = { vm.answer(null) })
    s.momentStore?.let { CheckinMoment(it, onDone = vm::momentDone) }
}

@Composable
fun PhoneScanScreen(
    state: PhoneScanUiState,
    onBack: () -> Unit,
    onTab: (BumpTab) -> Unit,
    onUseKiosk: () -> Unit,
    onToggle: (suspend () -> ByteArray?) -> Unit,
    onStartAuto: (suspend () -> ByteArray?) -> Unit = {},
    showCamera: Boolean = true,
) {
    var capture by remember { mutableStateOf<(suspend () -> ByteArray?)?>(null) }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(capture) {
        // vào màn là quét luôn (như Trang 4), 1 lần
        val cap = capture
        if (cap != null && !started) { started = true; onStartAuto(cap) }
    }
    val countdown = state.secondsLeft?.takeIf { state.status == SessionStatus.Scanning }?.let { stringResource(R.string.phone_scan_left, it) }
    ScanScreen(
        ScanUiState(
            cameraName = stringResource(R.string.phone_scan_camera),
            cameraOnline = true,
            topLabel = state.topName?.takeIf { state.topConfidence >= state.threshold },
            topConfidence = state.topConfidence,
            confirmedFrames = state.streak,
            totalFrames = state.confirmFrames,
            scanning = state.status == SessionStatus.Scanning,
        ),
        onBack = onBack,
        onNotifications = {},
        onToggleScan = { capture?.let(onToggle) },
        onPickCamera = onUseKiosk,
        onSelectTab = onTab,
        cameraImage = if (showCamera) ({ PhoneCamera(Modifier.fillMaxSize()) { capture = it } }) else null,
        statusText = state.errorRes?.let { stringResource(it) } ?: countdown,
        title = stringResource(R.string.phone_scan_title),
    )
}

/** Hình camera sau của điện thoại (CameraX: Preview + ImageCapture), báo hàm chụp 1 khung JPEG qua [onReady]. */
@Composable
private fun PhoneCamera(modifier: Modifier, onReady: (suspend () -> ByteArray?) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    LaunchedEffect(owner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            onReady { captureJpeg(context, imageCapture) }
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            // máy không có camera sau: vẫn chạy được bản giả (khung rỗng)
            onReady { null }
        } finally {
            provider.unbindAll()
        }
    }
    request?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier) }
}

/** Chụp 1 khung, xoay đúng chiều, thu cạnh dài ≤ 640 px (hợp đồng mục 2.2), nén JPEG 80%. Lỗi -> null. */
private suspend fun captureJpeg(context: Context, ic: ImageCapture): ByteArray? = suspendCancellableCoroutine { cont ->
    ic.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bytes = runCatching {
                    var bmp = image.toBitmap()
                    val rot = image.imageInfo.rotationDegrees
                    if (rot != 0) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
                    val scale = 640f / maxOf(bmp.width, bmp.height)
                    if (scale < 1f) bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                    ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
                }.getOrNull()
                image.close()
                if (cont.isActive) cont.resume(bytes)
            }

            override fun onError(exception: ImageCaptureException) {
                if (cont.isActive) cont.resume(null)
            }
        },
    )
}

/** Từ chối quyền camera: giải thích + nút (lần đầu: hỏi lại; đã từ chối: mở Cài đặt của app). */
@Composable
fun CameraDenied(onBack: () -> Unit, onTab: (BumpTab) -> Unit, onRetry: () -> Unit) {
    val c = BumpTheme.colors
    StatusScreen(
        title = stringResource(R.string.phone_scan_title),
        message = null,
        onBack = onBack,
        selectedTab = BumpTab.Explore,
        onSelectTab = onTab,
        content = {
            EmptyState(
                text = stringResource(R.string.phone_scan_denied),
                textColor = c.paper,
                picture = { ColorIcon(BumpIcons.Camera, BumpScale.w().dp * 0.32f, fill = c.turmeric) },
                buttonText = stringResource(R.string.phone_scan_open_settings),
                onButton = onRetry,
            )
        },
    )
}

private fun hasCamera(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
}
