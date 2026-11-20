package com.pbl4.food.v2.ui.common

import androidx.compose.ui.text.font.FontWeight
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.components.EmptyState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import com.pbl4.food.v2.ui.components.BumpScale
import androidx.compose.foundation.layout.Box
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
import com.pbl4.food.v2.ui.i18n.stringResource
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
 * Màn trạng thái dùng chung (mockup bump-man-thieu-3.png "Lỗi kết nối"; "Đang tải" không có mockup, mô tả trong
 * PROMPT-GEMINI-MAN-THIEU.md): header 3 khối như màn gốc (☰ nếu có [onMenu], không thì ←), thanh dưới nếu có [selectedTab].
 * - [loading] = true: nền giấy kem, vòng xoay vàng nghệ + "Đang tải…".
 * - Lỗi: nền chàm, minh họa (khi có [onRetry]: lỗi tải / mạng), câu chữ kem 0,075W, nút "Thử lại" rộng 0,82W.
 * Minh họa lỗi = `illus_plug_unplugged` (lượt E: phích buồn + ổ cắm, không vệt sơn đỏ theo ý người dùng 14/11 21:14).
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
    onMenu: (() -> Unit)? = null,
    /** Nội dung riêng thay cho câu + nút mặc định (nền chàm) */
    content: (@Composable () -> Unit)? = null,
) {
    val c = BumpTheme.colors
    val w = BumpScale.w().dp
    Scaffold(
        modifier = modifier,
        containerColor = if (loading) c.paper else c.indigo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            BumpHeader(
                title = title,
                start = when {
                    onMenu != null -> HeaderAction(BumpIcons.Menu, stringResource(R.string.cd_menu), onMenu)
                    onBack != null -> HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack)
                    else -> null
                },
            )
        },
        bottomBar = { if (selectedTab != null) BumpBottomNav(selected = selectedTab, onSelect = onSelectTab) },
    ) { innerPadding ->
        Box(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .then(if (loading) Modifier.paperGrain(c.ink, seed = 252) else Modifier.paperGrain(c.paper, alpha = 0.06f, seed = 251)),
        ) {
            if (loading) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(w * 0.06f)) {
                    CircularProgressIndicator(color = c.turmeric, trackColor = c.paper, strokeWidth = 5.dp, modifier = Modifier.size(w * 0.16f))
                    Text(stringResource(R.string.common_loading), style = scaled(BumpScale.sp(0.068f, 22f, 28f), FontWeight.SemiBold), color = c.ink)
                }
            } else if (content != null) {
                content()
            } else {
                EmptyState(
                    text = message.orEmpty(),
                    textColor = c.paper,
                    picture = if (onRetry != null) {
                        {
                            // ảnh nodpi: chỉ đặt width thì cao bị giữ ở cỡ gốc (441 px) -> phải có aspectRatio mới phóng đủ rộng
                            val plug = androidx.compose.ui.res.painterResource(R.drawable.illus_plug_unplugged)
                            androidx.compose.foundation.Image(
                                plug, contentDescription = null,
                                // mockup (phích + vệt sơn) 0,90W; hình mới không vệt sơn
                                modifier = Modifier.width(w * 0.9f).aspectRatio(plug.intrinsicSize.width / plug.intrinsicSize.height),
                            )
                        }
                    } else null,
                    buttonText = onRetry?.let { stringResource(R.string.common_retry) },
                    onButton = { onRetry?.invoke() },
                    // đo 15/11 (mockup bump-man-thieu-3 "Lỗi kết nối"): chữ hoa câu 0,071W, nút "Thử lại" 0,067W;
                    // thang 0,075W / 0,072W ra 0,054W / 0,051W (−24%) -> cỡ 0,099W / 0,094W
                    textSize = if (onRetry != null) BumpScale.sp(0.099f, 30f, 40f) else null,
                    buttonTextSize = if (onRetry != null) BumpScale.sp(0.094f, 30f, 38f) else null,
                )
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
