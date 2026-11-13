package com.pbl4.food.v2.ui.qr

import com.pbl4.food.v2.ui.components.BumpIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StampFrame
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.theme.BumpTheme

/** Nội dung mã QR app hiểu được. Thẻ quán: "pbl4://stores/<id>" (app tự đặt); camera: "pbl4://devices/join?code=..." (server). */
sealed interface QrTarget {
    data class Store(val id: Long) : QrTarget
    data class DeviceJoin(val code: String) : QrTarget
}

/** Đọc nội dung mã; mã lạ trả null (hàm thuần, có test). */
fun parseQr(raw: String): QrTarget? {
    val text = raw.trim()
    Regex("""^pbl4://stores/(\d+)/?$""").matchEntire(text)?.let { return QrTarget.Store(it.groupValues[1].toLong()) }
    Regex("""^pbl4://devices/join\?code=([A-Za-z0-9_-]+)$""").matchEntire(text)?.let { return QrTarget.DeviceJoin(it.groupValues[1]) }
    return null
}

/** Kết quả hiện ở thẻ dưới cùng Trang 17. */
@Immutable
data class QrUiState(
    val busy: Boolean = false,
    /** Tên quán / camera vừa quét được; bấm thẻ để mở */
    val resultName: String? = null,
    val resultIsCamera: Boolean = false,
    val errorRes: Int? = null,
)

/**
 * Trang 17 — Quét mã (mockup bump-dot-E.png, khung giữa). Quét bằng Google code scanner (người dùng chốt 13/11): màn quét
 * thật là giao diện của Google, KHÁC mockup. Trang này: nền chàm, khung 4 góc vàng tươi 0,72W chứa tranh thẻ quán + vệt
 * quét (giống mockup), nút "Quét" mở máy quét; quét xong hiện thẻ kem ghim + tên quán, bấm mở Trang 9.
 * Đèn pin ở header mockup: bỏ (máy quét của Google tự có).
 */
@Composable
fun QrScreen(
    state: QrUiState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onOpenResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        val frame = (w * 0.72f).coerceIn(220.dp, 340.dp)
        Scaffold(
            containerColor = c.indigo,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.qr_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                )
            },
        ) { inner ->
            Column(
                Modifier.padding(inner).fillMaxSize().padding(horizontal = side),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // bấm khung ngắm = quét lại (mockup không có nút "Quét")
                val scanDescription = stringResource(R.string.qr_scan)
                Box(
                    Modifier
                        .size(frame)
                        .clickable(role = Role.Button, onClick = onScan)
                        .semantics { contentDescription = scanDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    // TODO(asset): illus_qr_card tạm cắt từ bump-dot-E.png (chờ asset-frame.png ô 4)
                    androidx.compose.foundation.Image(
                        painterResource(R.drawable.illus_qr_card), contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(6.dp),
                    )
                    Corners(Modifier.fillMaxSize())
                    if (state.busy) CircularProgressIndicator(color = c.turmeric)
                }
                when {
                    state.resultName != null -> ResultChip(state.resultName, state.resultIsCamera, onOpenResult)
                    state.errorRes != null -> Text(stringResource(state.errorRes), style = BumpTheme.typography.body, color = c.paper, textAlign = TextAlign.Center)
                    else -> Box(Modifier.height(56.dp))
                }
            }
        }
    }
}

/** 4 góc vàng tươi nét 4dp dài 28dp (như ScanOverlay, spec 1.5). */
@Composable
private fun Corners(modifier: Modifier) {
    val c = BumpTheme.colors
    Canvas(modifier) {
        val s = 4.dp.toPx()
        val l = 28.dp.toPx()
        val w = size.width
        val h = size.height
        listOf(
            Offset(0f, 0f) to Offset(1f, 1f), Offset(w, 0f) to Offset(-1f, 1f),
            Offset(0f, h) to Offset(1f, -1f), Offset(w, h) to Offset(-1f, -1f),
        ).forEach { (p, d) ->
            drawLine(c.sun, p, p + Offset(d.x * l, 0f), s, StrokeCap.Round)
            drawLine(c.sun, p, p + Offset(0f, d.y * l), s, StrokeCap.Round)
        }
    }
}

@Composable
private fun ResultChip(name: String, isCamera: Boolean, onClick: () -> Unit) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.button
    Row(
        Modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(c.paper)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(c.ink, shape, seed = 171)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painterResource(if (isCamera) BumpIcons.Camera else BumpIcons.Pin),
            contentDescription = null, tint = c.brick, modifier = Modifier.size(26.dp),
        )
        Text(name, style = BumpTheme.typography.title, color = c.ink)
    }
}

// ---------- @Preview ----------

@Preview(name = "17 · Đã quét · 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun QrPreview() = BumpTheme { QrScreen(QrUiState(resultName = "Bún bò mụ Rơi"), {}, {}, {}) }

@Preview(name = "17 · Chưa quét · nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun QrPreviewSmall() = BumpTheme { QrScreen(QrUiState(), {}, {}, {}) }

@Preview(name = "17 · Mã lạ · cỡ chữ 1,3", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun QrPreviewBad() = BumpTheme { QrScreen(QrUiState(errorRes = R.string.qr_unknown), {}, {}, {}) }
