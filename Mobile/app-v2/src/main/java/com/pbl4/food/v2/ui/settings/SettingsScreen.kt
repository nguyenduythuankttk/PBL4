package com.pbl4.food.v2.ui.settings

import androidx.compose.ui.res.painterResource
import com.pbl4.food.v2.ui.components.ChevronRight
import androidx.compose.foundation.background
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.BumpScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpDialog
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpOutlineButton
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme

/** Camera của tài khoản trên Trang 15 (camera đầu tiên; có nhiều camera thì chọn ở Trang 4). */
@Immutable
data class SettingsCamera(val id: Long, val name: String, val online: Boolean, val isOwner: Boolean)

/** Dữ liệu Trang 15. [language] = "vi" | "en" | "ja". */
@Immutable
data class SettingsUiState(
    val language: String,
    val camera: SettingsCamera?,
    val email: String,
    /** Địa chỉ máy chủ app đang gọi; chỉ truyền ở bản debug (chuyển từ màn Đăng nhập sang, SUA-TRANG-10-17) */
    val serverUrl: String? = null,
)

/**
 * Trang 15 — Cài đặt (mockup bump-dot-D.png, khung phải; số đo SUA-LAN-2): hàng 1 cao 0,28W, hàng 2–4 cao 0,23W, cách 0,035W, icon 0,15W:
 * ngôn ngữ (địa cầu + nút vàng nghệ tên ngôn ngữ), camera (máy ảnh + tên + chấm trạng thái + nút tạo lại khóa),
 * Đổi email, Đổi mật khẩu (mũi tên); nút "Đăng xuất" viền đỏ gạch. Thanh dưới: tab người sáng.
 * Đổi mật khẩu chưa có API: bấm báo "chưa hỗ trợ" (người dùng chốt 13/11).
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onLanguage: () -> Unit,
    onRotateKey: () -> Unit,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
    onSelectTab: (BumpTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        val row1H = w * 0.28f // hàng ngôn ngữ (SUA-LAN-2 Trang 15)
        val rowH = w * 0.23f // hàng 2–4
        val icon = BumpScale.rowIcon() // 0,15W
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.settings_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                )
            },
            bottomBar = { BumpBottomNav(selected = BumpTab.Profile, onSelect = onSelectTab) },
        ) { inner ->
            BoxWithConstraints(Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 151)) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .padding(horizontal = side, vertical = w * 0.05f),
                    verticalArrangement = Arrangement.spacedBy(w * 0.035f),
                ) {
                    // ngôn ngữ: quả địa cầu có màu 0,17W + chip tên ngôn ngữ (viết bằng chính ngôn ngữ đó)
                    SettingRow(row1H, 151, onLanguage, stringResource(R.string.cd_settings_language)) {
                        // TODO(asset): quả địa cầu màu (Gemini lượt C); tạm: lòng xanh biển nhạt #9CC3CF
                        ColorIcon(BumpIcons.Globe, w * 0.17f, fill = GlobeBlue)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            Box(
                                Modifier
                                    .clip(BumpTheme.shapes.small)
                                    .background(c.turmeric)
                                    .handBorder(c.ink, BumpTheme.shapes.small, seed = 152, width = 2.dp)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(languageName(state.language), style = rowText(), color = c.ink)
                            }
                        }
                    }
                    // camera: máy ảnh lòng vàng nghệ (KHÔNG ô vuông bao quanh), chấm trạng thái, nút tạo lại khóa trên tròn vàng nhạt
                    val camera = state.camera
                    SettingRow(rowH, 153, null, null) {
                        ColorIcon(BumpIcons.Camera, icon, fill = c.turmeric)
                        if (camera == null) {
                            Text(stringResource(R.string.settings_no_camera), style = rowText(), color = c.ink, modifier = Modifier.weight(1f))
                        } else {
                            val status = stringResource(if (camera.online) R.string.cd_camera_online else R.string.cd_camera_offline, camera.name)
                            Row(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = status }, verticalAlignment = Alignment.CenterVertically) {
                                Text(camera.name, style = rowText(), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Box(Modifier.padding(start = 8.dp).size(12.dp).background(if (camera.online) c.moss else c.brick, CircleShape))
                            }
                            // chỉ chủ camera mới tạo lại khóa được
                            if (camera.isOwner) {
                                Box(
                                    Modifier
                                        .size(icon)
                                        .clip(CircleShape)
                                        .background(SyncCircle)
                                        .clickable(role = Role.Button, onClick = onRotateKey),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(painterResource(BumpIcons.Sync), contentDescription = stringResource(R.string.cd_rotate_key), tint = c.turmeric, modifier = Modifier.size(icon * 0.78f))
                                }
                            }
                        }
                    }
                    // TODO(asset): mũi tên ">" cuối hàng (mockup chevron mảnh, chờ ic_chevron Gemini lượt C) -> tạm ẩn
                    SettingRow(rowH, 154, onChangeEmail, null) {
                        ColorIcon(BumpIcons.Mail, icon, fill = MailCream)
                        Text(stringResource(R.string.settings_change_email), style = rowText(), color = c.ink, modifier = Modifier.weight(1f))
                    }
                    SettingRow(rowH, 155, onChangePassword, null) {
                        ColorIcon(BumpIcons.Lock, icon, fill = c.turmeric)
                        Text(stringResource(R.string.settings_change_password), style = rowText(), color = c.ink, modifier = Modifier.weight(1f))
                    }
                    // "Đăng xuất" ở ≈ 0,83H như mockup: đẩy xuống cuối vùng nội dung
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(w * 0.17f)
                            .clip(BumpTheme.shapes.button)
                            .background(c.paper)
                            .clickable(role = Role.Button, onClick = onLogout)
                            .handBorder(c.brick, BumpTheme.shapes.button, seed = 157),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.settings_logout), style = rowText().copy(fontWeight = FontWeight.Bold), color = c.brick)
                    }
                    state.serverUrl?.let {
                        Text(stringResource(R.string.login_server, it), style = BumpTheme.typography.caption, color = c.moss)
                    }
                }
            }
        }
    }
}

/** Màu tạm của SUA-LAN-2 mục 3 (ngoài bảng 7 màu, người dùng chỉ định). */
private val GlobeBlue = Color(0xFF9CC3CF)
private val MailCream = Color(0xFFEFE6CF)
private val SyncCircle = Color(0xFFF3DFA8)

@Composable
private fun SettingRow(
    height: androidx.compose.ui.unit.Dp,
    seed: Int,
    onClick: (() -> Unit)?,
    description: String?,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .background(c.paper)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .handBorder(c.ink, shape, seed = seed)
            .then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** Chữ hàng cài đặt: chữ hẹp SemiBold 0,075W (SUA-LAN-2 mục 2). */
@Composable
private fun rowText() = scaled(BumpScale.row(), FontWeight.SemiBold)

/** Tên ngôn ngữ viết bằng chính ngôn ngữ đó (spec 1.5 LanguageChips). */
@Composable
fun languageName(code: String): String = stringResource(
    when (code) {
        "en" -> R.string.lang_en
        "ja" -> R.string.lang_ja
        else -> R.string.lang_vi
    },
)

// ---------- hộp thoại của Trang 15 ----------

/** Chọn 1 trong 3 ngôn ngữ; ngôn ngữ đang dùng nền vàng nghệ. */
@Composable
fun LanguageDialog(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    BumpDialog(title = stringResource(R.string.settings_language_title), onDismiss = onDismiss, dismissText = stringResource(R.string.common_cancel)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("vi", "en", "ja").forEach { code ->
                val name = languageName(code)
                if (code == current) BumpButton(name, { onPick(code) }, Modifier.fillMaxWidth())
                else BumpOutlineButton(name, { onPick(code) }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Nhập email mới trước khi gửi mã (sau đó sang Trang 19). */
@Composable
fun NewEmailDialog(busy: Boolean, errorRes: Int?, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    BumpDialog(
        title = stringResource(R.string.settings_change_email),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.settings_send_code),
        onConfirm = { if (!busy) onSend(email) },
        dismissText = stringResource(R.string.common_cancel),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BumpTextField(
                email, { email = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.settings_new_email),
                icon = BumpIcons.Mail, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            errorRes?.let { Text(stringResource(it), style = BumpTheme.typography.label, color = BumpTheme.colors.brick) }
        }
    }
}

/** Khóa mới của camera: hiện 1 lần, cho bôi đen để chép vào Firmware/esp32-cam/secrets.h. */
@Composable
fun NewKeyDialog(key: String, onDismiss: () -> Unit) {
    BumpDialog(title = stringResource(R.string.settings_new_key_title), onDismiss = onDismiss, confirmText = stringResource(R.string.common_close), onConfirm = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_new_key_body), style = BumpTheme.typography.label, color = BumpTheme.colors.ink)
            SelectionContainer {
                Text(key, style = BumpTheme.typography.body, color = BumpTheme.colors.ink)
            }
        }
    }
}

// ---------- @Preview ----------

internal val PreviewSettings = SettingsUiState(
    language = "vi",
    camera = SettingsCamera(4, "Camera 4", online = true, isOwner = true),
    email = "minhanh@gmail.com",
)

@Composable
private fun SettingsPreview(state: SettingsUiState = PreviewSettings) {
    BumpTheme { SettingsScreen(state, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(name = "15 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun SettingsPreviewSmall() = SettingsPreview()

@Preview(name = "15 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun SettingsPreviewCommon() = SettingsPreview()

@Preview(name = "15 · Chưa có camera, tiếng Nhật", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun SettingsPreviewNoCamera() = SettingsPreview(PreviewSettings.copy(camera = null, language = "ja"))

@Preview(name = "15 · Cỡ chữ 1,3", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun SettingsPreviewFont() = SettingsPreview()

@Preview(name = "15 · Rất rộng 480×1000", widthDp = 480, heightDp = 1000)
@Composable
private fun SettingsPreviewWide() = SettingsPreview()
