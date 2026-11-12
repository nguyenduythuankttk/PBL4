package com.pbl4.food.v2.ui.components

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Màu icon trên thanh trạng thái / thanh điều hướng của hệ thống cho màn hiện tại.
 * darkStatusIcons = true khi nền dưới thanh trạng thái sáng (kem, vàng); false khi nền tối (đỏ gạch, xanh rêu, chàm).
 */
@Composable
fun SystemBarIcons(darkStatusIcons: Boolean, darkNavigationIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return // @Preview không có cửa sổ thật
    val window = (view.context as? Activity)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkStatusIcons
            isAppearanceLightNavigationBars = darkNavigationIcons
        }
    }
}
