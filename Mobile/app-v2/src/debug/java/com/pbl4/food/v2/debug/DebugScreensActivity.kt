package com.pbl4.food.v2.debug

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.ContentLang
import com.pbl4.food.v2.ui.detail.FoodDetailScreen
import com.pbl4.food.v2.ui.detail.PreviewDetailEn
import com.pbl4.food.v2.ui.detail.PreviewDetailJa
import com.pbl4.food.v2.ui.detail.PreviewDetailMissing
import com.pbl4.food.v2.ui.detail.PreviewDetailVi
import com.pbl4.food.v2.ui.home.HomeScreen
import com.pbl4.food.v2.ui.home.PreviewHome
import com.pbl4.food.v2.ui.result.PreviewResult
import com.pbl4.food.v2.ui.result.ResultScreen
import com.pbl4.food.v2.ui.scan.PreviewScan
import com.pbl4.food.v2.ui.scan.ScanScreen
import com.pbl4.food.v2.ui.theme.BumpTheme
import com.pbl4.food.v2.ui.unknown.PreviewUnknown
import com.pbl4.food.v2.ui.unknown.UnknownScreen

/**
 * Chỉ có trong bản debug: chạy các màn đã làm với dữ liệu giả trên điện thoại thật để chụp màn hình,
 * đối chiếu với mockup (spec 1.14). Trang 4 → bấm nút dừng → Trang 5 → bấm "Chi tiết" → Trang 6 → quay lại.
 * Trang 4: bấm thẻ camera -> Trang 7 (giả lập không nhận ra món), "Quét lại" -> Trang 4.
 * Home -> tab la bàn -> Trang 4; Home -> bấm ghim món -> Trang 6.
 * Mở thẳng 1 màn (home | home-expanded | scan | unknown | result | detail | detail-missing):
 * adb shell am start -n com.pbl4.food.v2/.debug.DebugScreensActivity --es screen detail
 * Giai đoạn 2 đổi thành màn Gallery liệt kê mọi màn / thành phần.
 */
class DebugScreensActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val start = intent.getStringExtra("screen") ?: "home"
        setContent {
            var screen by rememberSaveable { mutableStateOf(start) }
            var lang by rememberSaveable { mutableStateOf(ContentLang.VI) }
            var saved by rememberSaveable { mutableStateOf(false) }
            var scanning by rememberSaveable { mutableStateOf(true) }
            BumpTheme {
                when (screen) {
                    // Home: kéo / bấm tay nắm để mở tấm; bấm ghim món -> Trang 6; tab la bàn -> Trang 4
                    "home", "home-expanded" -> HomeScreen(
                        PreviewHome,
                        onMenu = {},
                        onNotifications = {},
                        onSearch = {},
                        onPin = { screen = "detail" },
                        onCart = {},
                        onStore = {},
                        onSelectTab = { if (it == BumpTab.Explore) screen = "scan" },
                        hasNewNotification = true,
                        initiallyExpanded = screen == "home-expanded",
                    )
                    // Trang 4: nút dừng = giả lập "đã chốt món" -> sang Trang 5
                    "scan" -> {
                        BackHandler { screen = "home" }
                        ScanScreen(
                            PreviewScan.copy(scanning = scanning),
                            onBack = { screen = "home" },
                            onNotifications = {},
                            onToggleScan = { if (scanning) screen = "result" else scanning = true },
                            // bấm thẻ camera = giả lập "không nhận ra món" -> Trang 7
                            onPickCamera = { screen = "unknown" },
                            onSelectTab = { if (it == BumpTab.Home) screen = "home" },
                            hasNewNotification = true,
                        )
                    }
                    // Trang 7: "Quét lại" -> Trang 4
                    "unknown" -> {
                        BackHandler { screen = "scan" }
                        UnknownScreen(
                            PreviewUnknown,
                            onBack = { screen = "scan" },
                            onNotifications = {},
                            onRescan = { screen = "scan" },
                            onFixDish = {},
                            hasNewNotification = true,
                        )
                    }
                    "detail", "detail-missing" -> {
                        BackHandler { screen = "result" }
                        // "detail-missing": món chưa có bản dịch EN/JA và chưa có thông tin dị ứng (spec 1.15)
                        val content = if (screen == "detail-missing") {
                            PreviewDetailMissing.copy(requestedLang = if (lang == ContentLang.VI) ContentLang.JA else lang)
                        } else {
                            when (lang) {
                                ContentLang.VI -> PreviewDetailVi
                                ContentLang.EN -> PreviewDetailEn
                                ContentLang.JA -> PreviewDetailJa
                            }
                        }
                        FoodDetailScreen(
                            content.copy(isSaved = saved),
                            onBack = { screen = "result" },
                            onToggleSave = { saved = !saved },
                            onSelectLang = { lang = it },
                            onFindStores = {},
                            onSelectTab = {},
                            hasNewNotification = true,
                        )
                    }
                    else -> ResultScreen(
                        PreviewResult,
                        onBack = {},
                        onDetails = { screen = "detail" },
                        onShowStores = {},
                        onNotifications = {},
                        onSelectTab = {},
                        hasNewNotification = true,
                    )
                }
            }
        }
    }
}
