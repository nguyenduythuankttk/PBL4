@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.util.Locale
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

// ================= Tài khoản =================

@Composable
fun AccountScreen(nav: Nav) {
    val scope = rememberCoroutineScope()
    val session = Local.session
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tài khoản", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item { if (session == null) GuestCard(nav) else ProfileCard(nav) }
            item { SectionTitle("Tiện ích") }
            item { NavRow(HistoryIcon, "Lịch sử", "Món, quán đã xem và từ khoá đã tìm") { nav.go("history") } }
            item { NavRow(Icons.Filled.Favorite, "Yêu thích", "${Local.favorites.size} mục đã lưu") { nav.go("favorites") } }
            item { NavRow(Icons.Filled.Add, "Đề nghị thêm quán", "Giới thiệu quán bạn biết") { nav.go("suggest") } }
            if (session != null) {
                item { NavRow(QrScanIcon, "Camera nhận diện", "Nhận diện món từ camera ESP32 hoặc ảnh tải lên") { nav.go("scans") } }
                item { NavRow(EditIcon, "Chỉnh sửa hồ sơ", "Tên, email, số điện thoại và ảnh đại diện") { nav.go("profile") } }
                item {
                    OutlinedButton(
                        onClick = { scope.launch { Api.logout() } },
                        modifier = Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 28.dp, bottom = 24.dp).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đăng xuất", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestCard(nav: Nav) {
    val c = MaterialTheme.colorScheme
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp),
        color = c.primaryContainer,
        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.2f)),
    ) {
        Column(Modifier.padding(gutter)) {
            Text("Chào bạn!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer)
            Text(
                "Đăng nhập để đồng bộ yêu thích và từ khoá tìm kiếm. Dữ liệu của khách được lưu riêng trên máy này.",
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onPrimaryContainer.copy(alpha = 0.9f),
            )
            // FlowRow: máy hẹp hoặc chữ to thì nút thứ hai xuống dòng, Row sẽ bóp chữ trong nút
            FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { nav.go("login") }, shape = RoundedCornerShape(12.dp)) { Text("Đăng nhập") }
                OutlinedButton(onClick = { nav.go("register") }, shape = RoundedCornerShape(12.dp)) { Text("Tạo tài khoản") }
            }
        }
    }
}

@Composable
private fun ProfileCard(nav: Nav) {
    val me = rememberLoader(Local.sessionGeneration) { Api.me() }
    val profile = (me.state as? Load.Ok)?.data
    val c = MaterialTheme.colorScheme
    AppCard(
        onClick = { nav.go("profile") },
        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(gutter), verticalAlignment = Alignment.CenterVertically) {
            Avatar(profile?.avatarUrl, profile?.username.orEmpty(), Modifier.size(64.dp.scaled))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                when (val s = me.state) {
                    Load.Loading -> Text("Đang tải hồ sơ…", color = c.onSurfaceVariant)
                    is Load.Err -> {
                        Text(s.message, color = c.error, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { me.load() }) { Text("Thử lại") }
                    }
                    is Load.Ok -> {
                        Text(s.data.username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(s.data.email, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        s.data.phone?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
                    }
                }
            }
            Surface(shape = CircleShape, color = c.primaryContainer) {
                Icon(EditIcon, "Chỉnh sửa hồ sơ", Modifier.padding(8.dp).size(18.dp), tint = c.onPrimaryContainer)
            }
        }
    }
}

@Composable
fun Avatar(url: String?, name: String, modifier: Modifier) {
    if (url != null) {
        NetImage(url, modifier.clip(CircleShape), contentDescription = "Ảnh đại diện")
    } else {
        Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    name.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = c.primaryContainer) {
                Icon(icon, null, Modifier.padding(10.dp).size(20.dp), tint = c.onPrimaryContainer)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.onSurfaceVariant)
        }
    }
}

// ================= Đăng nhập / đăng ký =================
// Theo bản thiết kế auth_experience.html: thẻ lật 3D giữa đăng nhập và đăng ký trên nền quầng sáng, hạt bụi trôi;
// ô nhập có icon, nhãn nổi lên thành thẻ màu nhấn; nút gradient. Màu lấy từ AppTheme (tông lá dứa), chữ như các màn khác.

@Composable
fun AuthScreen(nav: Nav, register: Boolean) {
    var isRegister by rememberSaveable { mutableStateOf(register) }
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var otp by rememberSaveable { mutableStateOf("") }
    var otpNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var sendingOtp by remember { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    // Đăng nhập Google/Facebook xong trong trình duyệt thì rời màn này
    if (Local.session != null) LaunchedEffect(Unit) { nav.back() }

    fun validate() = buildMap {
        if (isRegister && username.trim().length < 3) put("username", "Tên cần ít nhất 3 ký tự.")
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) put("email", "Email chưa đúng định dạng, ví dụ ten@gmail.com.")
        if (isRegister && otp.length != 6) put("otp", "Nhập mã 6 số được gửi tới email.")
        when {
            password.isEmpty() -> put("password", "Nhập mật khẩu.")
            isRegister && password.length < 6 -> put("password", "Mật khẩu cần ít nhất 6 ký tự.")
            password.toByteArray().size > 72 -> put("password", "Mật khẩu tối đa 72 ký tự.")
        }
        if (isRegister && phone.isNotBlank() && !e164.matches(toE164(phone))) {
            put("phone", "Số điện thoại chưa hợp lệ, ví dụ 0901234567.")
        }
    }

    fun sendOtp() {
        if (sendingOtp) return
        val to = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(to).matches()) {
            errors = errors + ("email" to "Email chưa đúng định dạng, ví dụ ten@gmail.com.")
            return
        }
        errors = errors - "email"
        serverError = null
        sendingOtp = true
        scope.launch {
            try {
                Api.sendOtp(to)
                otpNotice = "Đã gửi mã tới $to, kiểm tra hộp thư (cả mục Spam). Mã dùng được 10 phút."
            } catch (e: ApiException) {
                serverError = e.message
            } finally {
                sendingOtp = false
            }
        }
    }

    fun submit() {
        if (busy) return
        errors = validate()
        serverError = null
        if (errors.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                if (isRegister) {
                    Api.register(username.trim(), email.trim(), password, phone.takeIf { it.isNotBlank() }?.let(::toE164), otp)
                } else {
                    Api.login(email.trim(), password)
                }
                nav.back()
            } catch (e: ApiException) {
                serverError = e.message
            } finally {
                busy = false
            }
        }
    }

    fun oauth(provider: String) {
        serverError = null
        runCatching { uri.openUri(Api.oauthUrl(provider)) }.onFailure { serverError = "Không mở được trình duyệt trên máy." }
    }

    // Lật thẻ bằng đường cong có nảy như bản thiết kế; qua 90° thì vẽ mặt sau, quay sẵn 180° để chữ không bị ngược
    val flip = animateFloatAsState(
        if (isRegister) 180f else 0f,
        tween(800, easing = CubicBezierEasing(0.68f, -0.55f, 0.265f, 1.55f)),
        label = "flip",
    )
    val back by remember { derivedStateOf { flip.value > 90f } }
    val c = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize()) {
        AuthBackdrop(Modifier.matchParentSize())
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth()
                    .padding(start = gutter, top = 56.dp, end = gutter, bottom = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    Modifier.widthIn(max = 440.dp).fillMaxWidth().graphicsLayer {
                        rotationY = flip.value
                        cameraDistance = 12f * density
                    },
                    shape = RoundedCornerShape(28.dp),
                    color = c.surfaceContainerLow.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, c.outlineVariant),
                ) {
                    Column(
                        Modifier.graphicsLayer { if (back) rotationY = 180f }.padding(horizontal = 20.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            if (back) "Tạo tài khoản" else "Chào mừng trở lại",
                            Modifier.fillMaxWidth().semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall.copy(brush = Brush.linearGradient(listOf(c.onSurface, c.primary))),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            if (back) "Điền thông tin bên dưới để bắt đầu trải nghiệm" else "Nhập thông tin của bạn để truy cập tài khoản",
                            Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        AuthTabs(back) {
                            if (!busy) {
                                isRegister = it
                                errors = emptyMap()
                                serverError = null
                            }
                        }
                        if (back) {
                            AuthField(username, { username = it }, "Tên hiển thị", Icons.Filled.Person, errors["username"], ContentType.NewUsername, cap = KeyboardCapitalization.Words)
                        }
                        AuthField(email, { email = it }, "Email", Icons.Filled.Email, errors["email"], ContentType.EmailAddress, KeyboardType.Email)
                        if (back) {
                            AuthField(
                                otp, { v -> otp = v.filter(Char::isDigit).take(6) }, "Mã xác thực email", Icons.Filled.CheckCircle, errors["otp"],
                                keyboard = KeyboardType.NumberPassword,
                                trailing = {
                                    TextButton(onClick = ::sendOtp, enabled = !sendingOtp && !busy) {
                                        Text(if (otpNotice == null) "Gửi mã" else "Gửi lại")
                                    }
                                },
                            )
                            otpNotice?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                            }
                        }
                        AuthField(
                            password, { password = it }, "Mật khẩu", Icons.Filled.Lock, errors["password"],
                            if (back) ContentType.NewPassword else ContentType.Password,
                            KeyboardType.Password,
                            imeAction = if (back) ImeAction.Next else ImeAction.Done,
                            onDone = ::submit,
                            visual = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailing = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) EyeOffIcon else EyeIcon,
                                        if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu",
                                        tint = if (showPassword) c.primary else c.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                        if (back) {
                            AuthField(
                                phone, { phone = it }, "Số điện thoại (không bắt buộc)", Icons.Filled.Phone, errors["phone"], ContentType.PhoneNumber, KeyboardType.Phone,
                                imeAction = ImeAction.Done, onDone = ::submit,
                            )
                        }
                        serverError?.let {
                            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        GradientButton(
                            text = if (back) "Tạo tài khoản" else "Đăng nhập",
                            icon = if (back) PersonAddIcon else Icons.AutoMirrored.Filled.ArrowForward,
                            busy = busy,
                            onClick = ::submit,
                        )
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f), color = c.outlineVariant)
                            Text(
                                if (back) "HOẶC ĐĂNG KÝ BẰNG" else "HOẶC ĐĂNG NHẬP BẰNG",
                                Modifier.padding(horizontal = 12.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceVariant,
                            )
                            HorizontalDivider(Modifier.weight(1f), color = c.outlineVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SocialButton("Facebook", FacebookIcon, Color(0xFF1877F2), !busy, Modifier.weight(1f)) { oauth("facebook") }
                            SocialButton("Google", GoogleIcon, Color(0xFFEA4335), !busy, Modifier.weight(1f)) { oauth("google") }
                        }
                    }
                }
            }
        }
        IconButton(onClick = nav::back, modifier = Modifier.statusBarsPadding().padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
        }
    }
}

/** Hai tab dạng viên thuốc, tab đang chọn tô màu nhấn */
@Composable
private fun AuthTabs(register: Boolean, onSelect: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp).selectableGroup(),
) {
    listOf(false to "Đăng nhập", true to "Đăng ký").forEach { (tab, label) ->
        val c = MaterialTheme.colorScheme
        val on = tab == register
        val bg by animateColorAsState(if (on) c.primary else Color.Transparent, label = "tab")
        val fg by animateColorAsState(if (on) c.onPrimary else c.onSurfaceVariant, label = "tabText")
        Box(
            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                .selectable(on, role = Role.Tab, onClick = { onSelect(tab) }),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Ô nhập có icon bên trái; nhãn thu lên mép trên thì thành thẻ màu nhấn (đỏ khi có lỗi) */
@Composable
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    error: String?,
    type: ContentType? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    visual: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    cap: KeyboardCapitalization = KeyboardCapitalization.None,
) {
    val c = MaterialTheme.colorScheme
    val pill = if (error != null) c.error else c.primary
    val focus = remember { MutableInteractionSource() }
    // nhãn thu lên khi đang gõ hoặc đã có chữ, cùng nhịp 150ms với hiệu ứng của Material
    val up by animateFloatAsState(if (focus.collectIsFocusedAsState().value || value.isNotEmpty()) 1f else 0f, tween(150), label = "label")
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics { if (type != null) contentType = type },
        interactionSource = focus,
        label = {
            Text(
                label,
                Modifier.background(pill.copy(alpha = up), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
                color = lerp(LocalContentColor.current, if (error != null) c.onError else c.onPrimary, up),
                fontWeight = if (up > 0.5f) FontWeight.SemiBold else null,
            )
        },
        leadingIcon = { Icon(icon, null, Modifier.size(20.dp)) },
        trailingIcon = trailing,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = visual,
        keyboardOptions = KeyboardOptions(capitalization = cap, keyboardType = keyboard, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface.copy(alpha = 0.6f),
            errorContainerColor = c.surface.copy(alpha = 0.6f),
            focusedLeadingIconColor = c.primary,
        ),
    )
}

@Composable
private fun SocialButton(label: String, icon: ImageVector, tint: Color, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.height(48.dp),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ),
) {
    Icon(icon, null, Modifier.size(18.dp), tint = tint)
    Spacer(Modifier.width(8.dp))
    Text(label, fontWeight = FontWeight.SemiBold)
}

/** Nền: hai quầng sáng trôi qua lại mỗi chiều 10 giây và hạt bụi trôi chậm; máy tắt hiệu ứng động thì đứng yên */
@Composable
private fun AuthBackdrop(modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val moving = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val dust = remember { List(40) { Dust() } }
    // số giây từ lúc mở màn; chỉ đọc khi vẽ nên mỗi khung hình chỉ vẽ lại, không dựng lại giao diện
    val time = produceState(0f) {
        if (!moving) return@produceState
        val start = withFrameNanos { it }
        while (true) withFrameNanos { value = (it - start) / 1e9f }
    }
    Canvas(modifier) {
        val t = time.value
        // cos chu kỳ 20 giây: đi 10 giây rồi quay lại, chậm ở hai đầu như ease-in-out alternate của bản web
        fun glow(color: Color, x: Float, y: Float, delay: Float) {
            val p = (1 - cos((t + delay) / 20f * 2 * PI.toFloat())) / 2
            val r = 180.dp.toPx() * (1 + 0.2f * p)
            val center = Offset(x + 60.dp.toPx() * p, y + 40.dp.toPx() * p)
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent), center, r), r, center)
        }
        glow(c.primary, size.width * 0.2f, size.height * 0.2f, 0f)
        glow(c.tertiary, size.width * 0.75f, size.height * 0.8f, 5f)
        dust.forEach { d ->
            val x = (d.x * size.width + d.vx.dp.toPx() * t).mod(size.width)
            val y = (d.y * size.height + d.vy.dp.toPx() * t).mod(size.height)
            drawCircle(c.onSurfaceVariant, d.r.dp.toPx(), Offset(x, y), alpha = d.alpha)
        }
    }
}

/** Một hạt bụi: vị trí đầu theo tỉ lệ màn hình, vận tốc dp/giây */
private class Dust {
    val x = Random.nextFloat()
    val y = Random.nextFloat()
    val vx = Random.nextFloat() * 20 - 10
    val vy = Random.nextFloat() * 20 - 10
    val r = Random.nextFloat() * 1.5f + 0.5f
    val alpha = Random.nextFloat() * 0.5f + 0.2f
}

// Icon chưa có trong material-icons-core; logo Google theo Simple Icons (CC0)
private val EyeIcon = icon(
    "Visibility",
    "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z",
)
private val EyeOffIcon = icon(
    "VisibilityOff",
    "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z",
)
private val PersonAddIcon = icon(
    "PersonAdd",
    "M15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm-9-2V7H4v3H1v2h3v3h2v-3h3v-2H6zm9 4c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
)
private val FacebookIcon = icon("Facebook", "M14 7h3V3h-3c-2.76 0-5 2.24-5 5v2H6v4h3v8h4v-8h3l1-4h-4V8c0-.55.45-1 1-1z")
private val GoogleIcon = icon(
    "Google",
    "M12.48 10.92v3.28h7.84c-.24 1.84-.853 3.187-1.787 4.133-1.147 1.147-2.933 2.4-6.053 2.4-4.827 0-8.6-3.893-8.6-8.72s3.773-8.72 8.6-8.72c2.6 0 4.507 1.027 5.907 2.347l2.307-2.307C18.747 1.44 16.133 0 12.48 0 5.867 0 .307 5.387.307 12s5.56 12 12.173 12c3.573 0 6.267-1.173 8.373-3.36 2.16-2.16 2.84-5.213 2.84-7.667 0-.76-.053-1.467-.173-2.053H12.48z",
)

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String?,
    type: ContentType? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    visual: VisualTransformation = VisualTransformation.None,
    leading: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    cap: KeyboardCapitalization = KeyboardCapitalization.None,
    lines: Int = 1,
    readOnly: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val pill = if (error != null) c.error else c.primary
    val focus = remember { MutableInteractionSource() }
    val up by animateFloatAsState(if (focus.collectIsFocusedAsState().value || value.isNotEmpty()) 1f else 0f, tween(150), label = "fieldLabel")
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics { if (type != null) contentType = type },
        readOnly = readOnly,
        interactionSource = focus,
        label = {
            Text(
                label,
                Modifier.background(pill.copy(alpha = up), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
                color = lerp(LocalContentColor.current, if (error != null) c.onError else c.onPrimary, up),
                fontWeight = if (up > 0.5f) FontWeight.SemiBold else null,
            )
        },
        leadingIcon = leading?.let { { Icon(it, null, Modifier.size(20.dp)) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = lines == 1,
        minLines = lines,
        visualTransformation = visual,
        trailingIcon = trailing,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surfaceContainerLowest,
            unfocusedContainerColor = c.surfaceContainerLow,
            errorContainerColor = c.surfaceContainerLow,
            focusedLeadingIconColor = c.primary,
        ),
        keyboardOptions = KeyboardOptions(capitalization = cap, keyboardType = keyboard, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
}

private val e164 = Regex("^\\+[1-9]\\d{7,14}$")

// ================= Hồ sơ =================

/** GET/PATCH/DELETE /users/me; ảnh đại diện tải lên qua POST /uploads rồi gửi URL vào avatar_url */
@Composable
fun ProfileScreen(nav: Nav) {
    val me = rememberLoader(Local.sessionGeneration) { Api.me() }
    Scaffold(topBar = { BackBar("Chỉnh sửa hồ sơ", nav::back) }) { pad ->
        when (val s = me.state) {
            Load.Loading -> Loading(Modifier.fillMaxSize().padding(pad))
            is Load.Err -> ErrorState(s.message, Modifier.padding(pad)) { me.load() }
            is Load.Ok -> ProfileForm(nav, s.data, Modifier.padding(pad))
        }
    }
}

@Composable
private fun ProfileForm(nav: Nav, profile: Profile, modifier: Modifier) {
    var username by rememberSaveable { mutableStateOf(profile.username) }
    var phone by rememberSaveable { mutableStateOf(profile.phone.orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf(profile.avatarUrl) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        serverError = null
        scope.launch {
            try {
                avatar = Api.upload(readJpeg(context, uri, 512))
            } catch (e: ApiException) {
                serverError = e.message
            } finally {
                uploading = false
            }
        }
    }

    fun validate() = buildMap {
        if (username.trim().length < 3) put("username", "Tên cần ít nhất 3 ký tự.")
        when {
            // backend coi phone rỗng là không đổi, chưa có cách xoá số
            phone.isBlank() && profile.phone != null -> put("phone", "Chưa xoá được số điện thoại, nhập số mới hoặc giữ số cũ.")
            phone.isNotBlank() && !e164.matches(toE164(phone)) -> put("phone", "Số điện thoại chưa hợp lệ, ví dụ 0901234567.")
        }
    }

    fun submit() {
        if (busy || uploading) return
        errors = validate()
        serverError = null
        if (errors.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                Api.updateProfile(username.trim(), phone.takeIf { it.isNotBlank() }?.let(::toE164), avatar)
                Local.notify("Đã lưu hồ sơ.")
                nav.back()
            } catch (e: ApiException) {
                serverError = e.message
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                    Avatar(avatar, username, Modifier.size(96.dp.scaled))
                    if (uploading) CircularProgressIndicator()
                }
                TextButton(
                    onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !busy && !uploading,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(if (uploading) "Đang tải ảnh…" else "Đổi ảnh đại diện") }
                Field(username, { username = it }, "Tên hiển thị", errors["username"], ContentType.Username, leading = Icons.Filled.Person, cap = KeyboardCapitalization.Words)
                // không đổi được email: đăng nhập Google/Facebook tự gắn vào tài khoản có cùng email
                Field(profile.email, {}, "Email (không đổi được)", null, ContentType.EmailAddress, KeyboardType.Email, leading = Icons.Filled.Email, readOnly = true)
                Field(
                    phone, { phone = it }, "Số điện thoại", errors["phone"], ContentType.PhoneNumber, KeyboardType.Phone,
                    imeAction = ImeAction.Done, onDone = ::submit, leading = Icons.Filled.Phone,
                )
                serverError?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                GradientButton(text = "Lưu thay đổi", enabled = !uploading, busy = busy, onClick = ::submit)
            }
        }
        TextButton(
            onClick = {
                serverError = null // lỗi lưu hồ sơ cũ không được che mất lời cảnh báo xoá
                confirmDelete = true
            },
            enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Xoá tài khoản") }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("Xoá tài khoản?") },
            text = { Text(serverError ?: "Bạn sẽ bị đăng xuất và không đăng nhập lại bằng tài khoản này được nữa.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        busy = true
                        serverError = null
                        scope.launch {
                            try {
                                Api.deleteAccount()
                                nav.tab("account")
                            } catch (e: ApiException) {
                                serverError = e.message
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Đang xoá…" else "Xoá") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false }) { Text("Huỷ") } },
        )
    }
}

// ================= Lịch sử =================

@Composable
fun HistoryScreen(nav: Nav) {
    var confirm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SearchEntry?>(null) }
    var keyword by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<SearchEntry?>(null) }
    val empty = Local.viewed.isEmpty() && Local.keywords.isEmpty()
    val c = MaterialTheme.colorScheme
    Scaffold(topBar = {
        BackBar("Lịch sử", nav::back) {
            if (!empty) TextButton(onClick = { confirm = true }) { Text("Xoá tất cả") }
        }
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item {
                Text(
                    if (Local.session == null) "Lịch sử của khách được lưu riêng trên máy."
                    else "Từ khoá được lưu vào tài khoản. Mục đã xem chỉ lưu trên máy, riêng cho tài khoản này.",
                    Modifier.padding(horizontal = gutter, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
                if (Local.busy) Loading(Modifier.height(48.dp))
                Local.syncError?.let { ErrorState(it) { Local.refresh() } }
            }
            if (empty) {
                item {
                    EmptyState(
                        HistoryIcon, "Chưa có lịch sử", "Món, quán bạn đã xem và từ khoá đã tìm sẽ hiện ở đây.",
                        actionLabel = "Khám phá",
                    ) { nav.tab("home") }
                }
            }
            if (Local.session != null && Local.history.isNotEmpty()) {
                item { SectionTitle("Từ khoá đã tìm") }
                items(Local.history, key = { "history:${it.id}" }) { entry ->
                    AppCard(
                        onClick = { nav.go("search/" + Uri.encode(entry.keyword)) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 4.dp).animateItem(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(HistoryIcon, null, Modifier.size(18.dp), tint = c.primary)
                            Text(
                                entry.keyword,
                                Modifier.weight(1f).padding(start = 10.dp),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                            TextButton(enabled = !Local.busy, onClick = { editing = entry; keyword = entry.keyword }) { Text("Sửa") }
                            TextButton(enabled = !Local.busy, onClick = { deleting = entry }) { Text("Xoá", color = c.error) }
                        }
                    }
                }
            } else if (Local.session == null && Local.keywords.isNotEmpty()) {
                item { SectionTitle("Từ khoá đã tìm") }
                item {
                    FlowRow(Modifier.padding(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Local.keywords.forEach { k -> AssistChip(onClick = { nav.go("search/" + Uri.encode(k)) }, label = { Text(k) }) }
                    }
                }
            }
            if (Local.viewed.isNotEmpty()) {
                item { SectionTitle("Đã xem gần đây") }
                items(Local.viewed, key = { it.kind + it.id }) { s ->
                    SavedRow(s, Modifier.animateItem(), onClick = { nav.go("${s.kind}/${s.id}") }) {
                        Text(
                            DateUtils.getRelativeTimeSpanString(s.at).toString(),
                            Modifier.padding(end = 12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { if (!Local.busy) confirm = false },
            title = { Text("Xoá toàn bộ lịch sử?") },
            text = { Text(Local.syncError ?: if (Local.session == null) "Lịch sử khách trên máy này sẽ bị xoá." else "Từ khoá của tài khoản trên máy chủ và mục đã xem trên máy này sẽ bị xoá.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        Local.clearHistory { confirm = false }
                    },
                    enabled = !Local.busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Xoá") }
            },
            dismissButton = { TextButton(enabled = !Local.busy, onClick = { confirm = false }) { Text("Huỷ") } },
        )
    }
    editing?.let { entry ->
        AlertDialog(
            onDismissRequest = { if (!Local.busy) editing = null }, title = { Text("Sửa từ khoá") },
            text = { Column {
                OutlinedTextField(value = keyword, onValueChange = { if (it.length <= 255) keyword = it }, label = { Text("Từ khoá") }, enabled = !Local.busy, shape = RoundedCornerShape(14.dp))
                Local.syncError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton(enabled = !Local.busy && keyword.isNotBlank(), onClick = { Local.editKeyword(entry.id, keyword) { editing = null } }) { Text(if (Local.busy) "Đang lưu…" else "Lưu") } },
            dismissButton = { TextButton(enabled = !Local.busy, onClick = { editing = null }) { Text("Huỷ") } },
        )
    }
    deleting?.let { entry ->
        AlertDialog(
            onDismissRequest = { if (!Local.busy) deleting = null }, title = { Text("Xoá từ khoá?") },
            text = { Text(Local.syncError ?: "Xoá “${entry.keyword}” khỏi lịch sử tìm kiếm của bạn.") },
            confirmButton = { TextButton(enabled = !Local.busy, onClick = { Local.deleteKeyword(entry.id) { deleting = null } }) { Text("Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(enabled = !Local.busy, onClick = { deleting = null }) { Text("Huỷ") } },
        )
    }
}

// ================= Camera nhận diện =================

/**
 * Ảnh trong máy hoặc vừa chụp -> POST /scans. Server báo recognized (món đầu đạt ngưỡng AI_MIN_CONFIDENCE, mặc định 60%)
 * thì mở luôn trang món để xem quán bán; không thì về danh sách Camera nhận diện để người dùng xem gợi ý và chọn món đúng
 */
suspend fun recognizePhoto(context: Context, uri: Uri, nav: Nav) {
    try {
        val scan = Api.scanPhoto(readJpeg(context, uri, 1280))
        val top = scan.results.firstOrNull()
        if (top != null && scan.recognized) {
            Local.notify("Nhận ra ${top.foodName} (${(top.confidence * 100).toInt()}%), đây là các quán đang bán.")
            return nav.go("food/${top.foodId}")
        }
        Local.notify(
            if (top == null) "Không nhận ra món nào, chọn món đúng giúp mình nhé."
            else "Không nhận diện được (AI chỉ chắc ${(top.confidence * 100).toInt()}%), xem gợi ý rồi chọn món đúng nhé.",
        )
        if (nav.current != "scans") nav.go("scans")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Local.notify(errorText(e))
    }
}

/**
 * Món camera ESP32 đã chốt (AI xem video liên tục, 6 khung liền cùng 1 món) hoặc ảnh tải lên từ máy. Chạm vào món để xem quán bán.
 * Người dùng bấm Đúng / chọn món khác: đó là dữ liệu web admin dùng để đo độ chính xác AI từng món.
 */
@Composable
fun ScansScreen(nav: Nav) {
    val data = rememberLoader(Local.sessionGeneration) { Api.scans() }
    // camera mình sở hữu hoặc đã quét QR: chạm để xem trực tiếp (điện thoại cùng WiFi với camera)
    val cameras = rememberLoader(Local.sessionGeneration) { Api.devices() }
    // Camera chốt món liên tục (PA 1a) nên tự tải lại mỗi 3 giây, chỉ khi app đang mở trên màn hình
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(data, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(3_000)
                if (data.state != Load.Loading && !data.refreshing) data.load(refresh = true)
                if (cameras.state != Load.Loading && !cameras.refreshing) cameras.load(refresh = true) // chấm bật/tắt
            }
        }
    }
    // danh mục món để chọn lại khi AI đoán sai, và để hiện tên món đã chốt không nằm trong top-3
    val catalog = rememberLoader(Unit) { allPages { Api.foods("", it) } }
    fun foodName(id: Long): String =
        (catalog.state as? Load.Ok)?.data?.firstOrNull { it.id == id }?.name ?: "Món #$id"
    var picking by remember { mutableStateOf<ScanItem?>(null) }
    var saving by remember { mutableStateOf<Long?>(null) } // scan đang gửi xác nhận
    val scope = rememberCoroutineScope()
    fun confirm(scan: ScanItem, foodId: Long, done: () -> Unit = {}) {
        if (saving != null) return
        saving = scan.id
        scope.launch {
            try {
                Api.confirmScan(scan.id, foodId)
                done()
                data.load(refresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Local.notify(errorText(e))
            } finally {
                saving = null
            }
        }
    }
    val context = LocalContext.current
    var uploading by remember { mutableStateOf(false) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null || uploading) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            try {
                recognizePhoto(context, uri, nav)
                data.load(refresh = true)
            } finally {
                uploading = false
            }
        }
    }
    // LazyColumn có key giữ nguyên thẻ đang ở trên cùng khi có scan mới chèn lên đầu (ảnh vừa tải, camera vừa chụp),
    // nên thẻ mới nằm khuất phía trên: đang xem ở đầu danh sách thì cuộn lên cho thấy nó
    val listState = rememberLazyListState()
    val newest = (data.state as? Load.Ok)?.data?.firstOrNull()?.id
    LaunchedEffect(newest) { if (listState.firstVisibleItemIndex <= 1) listState.animateScrollToItem(0) }
    Scaffold(
        topBar = {
            BackBar("Camera nhận diện", nav::back) {
                TextButton(enabled = !data.refreshing, onClick = { data.load(refresh = true) }) { Text("Tải lại") }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (!uploading) pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                icon = { if (uploading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.Add, null) },
                text = { Text(if (uploading) "Đang nhận diện…" else "Tải ảnh lên") },
            )
        },
    ) { pad ->
        when (val s = data.state) {
            Load.Loading -> Loading(Modifier.fillMaxSize().padding(pad))
            is Load.Err -> ErrorState(s.message, Modifier.padding(pad)) { data.load() }
            // chừa chỗ dưới cùng để nút "Tải ảnh lên" không che thẻ cuối
            is Load.Ok -> LazyColumn(Modifier.fillMaxSize().padding(pad), state = listState, contentPadding = PaddingValues(bottom = 88.dp)) {
                val devices = (cameras.state as? Load.Ok)?.data.orEmpty()
                if (devices.isNotEmpty()) item(key = "cameras") { CameraChips(devices) { nav.go("live/$it") } }
                if (s.data.isEmpty()) item {
                    EmptyState(
                        QrScanIcon, "Chưa có ảnh nào",
                        if (PHONE_CAMERA_TEST) "Bấm nút chụp ở giữa thanh dưới để chụp món, hoặc Tải ảnh lên từ ảnh trong máy."
                        else "Quét QR của camera bằng nút giữa thanh dưới rồi đặt món trước camera: AI tự chốt món sau 6 khung hình và gửi kết quả về đây. Hoặc Tải ảnh lên từ ảnh trong máy.",
                    )
                }
                items(s.data, key = { it.id }) { scan ->
                    ScanRow(
                        scan, ::foodName, saving == scan.id, enabled = saving == null, Modifier.animateItem(),
                        onFood = { nav.go("food/$it") }, onConfirm = { confirm(scan, it) }, onPick = { picking = scan },
                    )
                }
            }
        }
    }
    picking?.let { scan ->
        FoodPickerSheet(scan, catalog, busy = saving == scan.id, onDismiss = { picking = null }) { confirm(scan, it) { picking = null } }
    }
}

/** Camera mình sở hữu hoặc đã quét QR; chấm màu chính = ESP gửi heartbeat trong 3 phút gần đây */
@Composable
private fun CameraChips(cameras: List<Device>, onOpen: (Long) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp)) {
        Text("Xem trực tiếp", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cameras.forEach { d ->
                val online = Esp.isOnline(d.lastSeenAt)
                AssistChip(
                    onClick = { onOpen(d.id) },
                    label = { Text(d.name + if (online) "" else " · tắt", maxLines = 1) },
                    leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(if (online) c.primary else c.outline)) },
                )
            }
        }
    }
}

@Composable
private fun ScanRow(
    scan: ScanItem, foodName: (Long) -> String, busy: Boolean, enabled: Boolean, modifier: Modifier = Modifier,
    onFood: (Long) -> Unit, onConfirm: (Long) -> Unit, onPick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    AppCard(modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp)) {
            NetImage(scan.imageUrl, Modifier.size(96.dp.scaled).clip(RoundedCornerShape(12.dp)), "Ảnh chụp")
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    // server trả RFC3339 theo giờ máy chủ: "2026-10-21T19:03:21+07:00" -> "2026-10-21 19:03"
                    scan.createdAt.take(16).replace('T', ' ') + if (scan.fromCamera) " · Camera" else " · Tải lên",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                )
                if (!scan.recognized) Text(
                    if (scan.results.isEmpty()) "Không nhận ra món nào" else "Không nhận diện được, có thể là:",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
                scan.results.take(3).forEachIndexed { i, r ->
                    val top = i == 0 && scan.recognized
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onFood(r.foodId) }.padding(vertical = 4.dp),
                    ) {
                        Text(
                            "${r.foodName} · ${(r.confidence * 100).toInt()}%",
                            style = if (top) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                            fontWeight = if (top) FontWeight.Bold else FontWeight.Normal,
                            color = if (top) c.primary else c.onSurface,
                        )
                        LinearProgressIndicator(
                            progress = { r.confidence.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 3.dp).height(4.dp).clip(CircleShape),
                            color = if (top) c.primary else c.secondary,
                            trackColor = c.surfaceVariant,
                        )
                    }
                }
                val confirmed = scan.confirmedFoodId
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    when {
                        busy -> CircularProgressIndicator(Modifier.padding(vertical = 8.dp).size(20.dp), strokeWidth = 2.dp)
                        confirmed != null -> {
                            Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = c.primary)
                            Text(
                                "Đã xác nhận: " + (scan.results.firstOrNull { it.foodId == confirmed }?.foodName ?: foodName(confirmed)),
                                Modifier.padding(start = 4.dp).weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            TextButton(enabled = enabled, onClick = onPick) { Text("Sửa") }
                        }
                        // máy hẹp: "Sai, chọn món khác" xuống dòng thay vì bị bóp thành 2 dòng chữ cạnh nút "Đúng"
                        else -> FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                            scan.results.firstOrNull()?.takeIf { scan.recognized }?.let { top ->
                                OutlinedButton(enabled = enabled, onClick = { onConfirm(top.foodId) }, shape = RoundedCornerShape(10.dp)) { Text("Đúng") }
                            }
                            TextButton(enabled = enabled, onClick = onPick) { Text(if (scan.recognized) "Sai, chọn món khác" else "Chọn món đúng") }
                        }
                    }
                }
            }
        }
    }
}

/** Chọn món đúng cho ảnh: món AI đoán đứng đầu, sau đó cả danh mục, gõ để lọc (không dấu vẫn khớp) */
@Composable
private fun FoodPickerSheet(scan: ScanItem, catalog: Loader<List<Food>>, busy: Boolean, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // sheet tự đẩy lên trên bàn phím; danh sách co lại cho vừa chỗ còn lại để nút Huỷ và các món không bị bàn phím che
        Column(Modifier.fillMaxWidth().padding(horizontal = gutter)) {
            Text("Món trong ảnh là gì?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                q, { q = it },
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                label = { Text("Tìm món") },
                singleLine = true,
                enabled = !busy,
                shape = RoundedCornerShape(16.dp),
            )
            when (val s = catalog.state) {
                Load.Loading -> Loading(Modifier.fillMaxWidth().height(160.dp))
                is Load.Err -> ErrorState(s.message) { catalog.load() }
                is Load.Ok -> {
                    val guesses = scan.results.associate { it.foodId to it.confidence }
                    val rows = s.data.filter { q.isBlank() || matches(it.name, q) }.sortedByDescending { guesses[it.id] ?: -1.0 }
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 420.dp)) {
                        if (rows.isEmpty()) item { Text("Không có món nào khớp “$q”.", Modifier.padding(vertical = 16.dp)) }
                        items(rows, key = { it.id }) { f ->
                            ListItem(
                                headlineContent = { Text(f.name) },
                                supportingContent = guesses[f.id]?.let { { Text("AI đoán ${(it * 100).toInt()}%") } },
                                trailingContent = if (f.id == scan.confirmedFoodId) { { Icon(Icons.Filled.Check, "Đang chọn", tint = MaterialTheme.colorScheme.primary) } } else null,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { onPick(f.id) },
                            )
                        }
                    }
                }
            }
            if (busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(8.dp).size(24.dp), strokeWidth = 2.dp)
            TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) { Text("Huỷ") }
        }
    }
}

// ================= Thêm / đề nghị quán =================

/**
 * Admin: thêm quán ngay qua POST /admin/stores.
 * User: gửi đề nghị qua POST /store-suggestions, admin duyệt trên web mới thành quán.
 * Ảnh tải lên R2 ngay khi chọn (POST /uploads), form chỉ gửi link.
 */
@Composable
fun SuggestStoreScreen(nav: Nav) {
    val admin = Local.session?.isAdmin == true
    var name by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf("07:00") }
    var close by rememberSaveable { mutableStateOf("22:00") }
    var place by rememberSaveable { mutableStateOf<Place?>(null) }
    var images by rememberSaveable { mutableStateOf(listOf<String>()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        val p = place
        errors = buildMap {
            if (name.isBlank()) put("name", "Nhập tên quán.")
            if (p == null) put("place", "Chọn vị trí quán trên bản đồ.")
            if (address.isBlank()) put("address", "Nhập địa chỉ quán.")
            if (phone.trim().length > 20) put("phone", "Số điện thoại tối đa 20 ký tự.")
        }
        serverError = null
        if (errors.isNotEmpty() || p == null) return
        busy = true
        scope.launch {
            try {
                val created = Api.createStore(name.trim(), address.trim(), phone.trim().ifEmpty { null }, p, open, close, images, admin)
                if (created != null) nav.replace("store/${created.id}")
                else {
                    Local.notify("Đã gửi đề nghị, quản trị viên sẽ xem xét và thêm quán.")
                    nav.back()
                }
            } catch (e: ApiException) {
                serverError = e.message
            } finally {
                busy = false
            }
        }
    }

    Scaffold(topBar = { BackBar(if (admin) "Thêm quán" else "Đề nghị thêm quán", nav::back) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (admin) "Quán thêm ở đây hiện ngay cho mọi người. Thực đơn quản lý trên web admin."
                else "Biết một quán ngon chưa có trong ứng dụng? Gửi thông tin để quản trị viên xem xét và thêm vào.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field(name, { name = it }, "Tên quán *", errors["name"], leading = RestaurantIcon, cap = KeyboardCapitalization.Words)
                    LocationField(place, errors["place"]) { picking = true }
                    Field(address, { address = it }, "Địa chỉ *", errors["address"], leading = Icons.Filled.LocationOn, cap = KeyboardCapitalization.Sentences)
                    Field(phone, { phone = it }, "Số điện thoại của quán", errors["phone"], keyboard = KeyboardType.Phone, leading = Icons.Filled.Phone)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TimeField("Giờ mở cửa", open, Modifier.weight(1f)) { open = it }
                        TimeField("Giờ đóng cửa", close, Modifier.weight(1f)) { close = it }
                    }
                    if (Local.session == null) {
                        Text("Đăng nhập để gửi đề nghị kèm ảnh quán.", style = MaterialTheme.typography.bodyMedium)
                        GradientButton(text = "Đăng nhập", onClick = { nav.go("login") })
                        return@Column
                    }
                    Text("Ảnh quán (không bắt buộc, ảnh đầu là ảnh bìa)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    val uploading = ImagePicker(images, { images = it }, max = 10, enabled = !busy)
                    serverError?.let {
                        Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                    }
                    GradientButton(
                        text = if (admin) "Thêm quán" else "Gửi đề nghị",
                        enabled = !uploading,
                        busy = busy,
                        onClick = ::submit,
                    )
                }
            }
        }
    }
    if (picking) {
        LocationPicker("Vị trí của quán", place, onDismiss = { picking = false }) { picked, _ ->
            place = picked
            if (address.isBlank()) picked.address?.let { address = it }
            errors = errors - "place"
            picking = false
        }
    }
}

private fun coords(p: Place) = "%.6f, %.6f".format(Locale.US, p.lat, p.lng)

@Composable
private fun LocationField(place: Place?, error: String?, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column {
        AppCard(
            onClick = onPick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = c.surfaceContainerLow,
            border = BorderStroke(1.dp, if (error != null) c.error else c.outline),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, tint = c.primary)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Vị trí trên bản đồ *", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(place?.let { it.address ?: coords(it) } ?: "Chưa chọn", style = MaterialTheme.typography.bodyLarge, fontWeight = if (place != null) FontWeight.Medium else FontWeight.Normal)
                    place?.let { Text(coords(it), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                }
                Text(if (place == null) "Chọn" else "Đổi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = c.primary)
            }
        }
        error?.let {
            Text(it, Modifier.padding(start = 16.dp, top = 4.dp), style = MaterialTheme.typography.bodySmall, color = c.error)
        }
    }
}

/** Ô giờ "HH:MM" chỉ đọc, chạm để mở đồng hồ 24h */
@Composable
private fun TimeField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box(modifier) {
        OutlinedTextField(
            value, {},
            Modifier.fillMaxWidth(),
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surfaceContainerLowest,
                unfocusedContainerColor = c.surfaceContainerLow,
            ),
        )
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Chọn $label") { open = true })
    }
    if (open) {
        val (h, m) = value.split(":").map(String::toInt)
        val state = rememberTimePickerState(h, m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange("%02d:%02d".format(Locale.US, state.hour, state.minute))
                    open = false
                }) { Text("Xong") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Huỷ") } },
            text = { TimePicker(state) },
        )
    }
}
