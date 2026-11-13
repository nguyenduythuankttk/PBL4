package com.pbl4.food.v2.ui.common

import com.pbl4.food.v2.ui.components.BumpIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Màn trạng thái dùng chung khi chưa có mockup (khung-con-thieu.md: "màn lỗi / màn trống / đang tải dùng chung",
 * TỰ SUY theo spec): header 3 khối như màn gốc, nền chàm, câu ngắn chữ kem, nút thử lại nếu có.
 * [loading] = true: vòng xoay vàng tươi thay cho câu chữ.
 */
@Composable
fun StatusScreen(
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onBack: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    selectedTab: BumpTab? = null,
    onSelectTab: (BumpTab) -> Unit = {},
) {
    val c = BumpTheme.colors
    Scaffold(
        modifier = modifier,
        containerColor = c.indigo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            BumpHeader(
                title = title,
                start = onBack?.let { HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), it) },
            )
        },
        bottomBar = { if (selectedTab != null) BumpBottomNav(selected = selectedTab, onSelect = onSelectTab) },
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .paperGrain(c.paper, alpha = 0.06f, seed = 251)
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loading) {
                CircularProgressIndicator(color = c.sun, trackColor = c.indigo, modifier = Modifier.size(48.dp))
            }
            message?.let { Text(it, style = BumpTheme.typography.body, color = c.paper, textAlign = TextAlign.Center) }
            if (onRetry != null) {
                BumpButton(stringResource(R.string.common_retry), onRetry, Modifier.fillMaxWidth(0.6f))
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun StatusScreenPreview() {
    BumpTheme {
        StatusScreen(
            title = "Nhận diện",
            message = "Không kết nối được máy chủ. Kiểm tra WiFi và địa chỉ máy chủ.",
            onBack = {},
            onRetry = {},
            selectedTab = BumpTab.Explore,
        )
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun LoadingScreenPreview() {
    BumpTheme { StatusScreen(title = "Chi tiết", message = null, loading = true, onBack = {}, modifier = Modifier.background(BumpTheme.colors.indigo)) }
}
