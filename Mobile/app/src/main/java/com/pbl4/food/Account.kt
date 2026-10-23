@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberTimePickerState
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
import java.util.Locale

// ================= Tài khoản =================

@Composable
fun AccountScreen(nav: Nav) {
    val scope = rememberCoroutineScope()
    val session = Local.session
    Scaffold(topBar = { TopAppBar(title = { Text("Tài khoản") }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item { if (session == null) GuestCard(nav) else ProfileCard() }
            item { SectionTitle("Tiện ích") }
            item { NavRow(HistoryIcon, "Lịch sử", "Món, quán đã xem và từ khoá đã tìm") { nav.go("history") } }
            item { NavRow(Icons.Filled.Favorite, "Yêu thích", "${Local.favorites.size} mục đã lưu") { nav.tab("favorites") } }
            item { NavRow(Icons.Filled.Add, "Đề nghị thêm quán", "Giới thiệu quán bạn biết") { nav.go("suggest") } }
            if (session != null) {
                item { NavRow(QrScanIcon, "Camera nhận diện", "Món camera ESP32 đã chụp và nhận diện") { nav.go("scans") } }
                item { NavRow(Icons.Filled.Add, "Chỉnh sửa hồ sơ", "Tên, email, số điện thoại và ảnh đại diện") { nav.go("profile") } }
                item {
                    OutlinedButton(
                        onClick = { scope.launch { Api.logout() } },
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 24.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đăng xuất")
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestCard(nav: Nav) = Surface(
    Modifier.fillMaxWidth().padding(16.dp),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
) {
    Column(Modifier.padding(16.dp)) {
        Text("Chào bạn!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Đăng nhập để đồng bộ yêu thích và từ khoá tìm kiếm. Dữ liệu của khách được lưu riêng trên máy này.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { nav.go("login") }) { Text("Đăng nhập") }
            OutlinedButton(onClick = { nav.go("register") }) { Text("Tạo tài khoản") }
        }
    }
}

@Composable
private fun ProfileCard() {
    val me = rememberLoader(Local.sessionGeneration) { Api.me() }
    val profile = (me.state as? Load.Ok)?.data
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(profile?.avatarUrl, profile?.username.orEmpty(), Modifier.size(64.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            when (val s = me.state) {
                Load.Loading -> Text("Đang tải hồ sơ…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                is Load.Err -> {
                    Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { me.load() }) { Text("Thử lại") }
                }
                is Load.Ok -> {
                    Text(s.data.username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.data.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.data.phone?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
private fun Avatar(url: String?, name: String, modifier: Modifier) {
    if (url != null) {
        NetImage(url, modifier.clip(CircleShape), contentDescription = "Ảnh đại diện")
    } else {
        Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    name.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(title) },
    supportingContent = { Text(sub) },
    leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(onClick = onClick),
)

// ================= Đăng nhập / đăng ký =================

@Composable
fun AuthScreen(nav: Nav, register: Boolean) {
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
        if (register && username.trim().length < 3) put("username", "Tên cần ít nhất 3 ký tự.")
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) put("email", "Email chưa đúng định dạng, ví dụ ten@gmail.com.")
        if (register && otp.length != 6) put("otp", "Nhập mã 6 số được gửi tới email.")
        when {
            password.isEmpty() -> put("password", "Nhập mật khẩu.")
            register && password.length < 6 -> put("password", "Mật khẩu cần ít nhất 6 ký tự.")
            password.toByteArray().size > 72 -> put("password", "Mật khẩu tối đa 72 ký tự.")
        }
        if (register && phone.isNotBlank() && !e164.matches(toE164(phone))) {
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
                if (register) {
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

    Scaffold(topBar = { BackBar(if (register) "Tạo tài khoản" else "Đăng nhập", nav::back) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (register) {
                Field(username, { username = it }, "Tên hiển thị", errors["username"], ContentType.NewUsername, cap = KeyboardCapitalization.Words)
            }
            Field(email, { email = it }, "Email", errors["email"], ContentType.EmailAddress, KeyboardType.Email)
            if (register) {
                Field(
                    otp, { v -> otp = v.filter(Char::isDigit).take(6) }, "Mã xác thực email", errors["otp"],
                    keyboard = KeyboardType.NumberPassword,
                    trailing = {
                        TextButton(onClick = ::sendOtp, enabled = !sendingOtp && !busy) {
                            Text(if (otpNotice == null) "Gửi mã" else "Gửi lại")
                        }
                    },
                )
                otpNotice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Field(
                password, { password = it }, "Mật khẩu", errors["password"],
                if (register) ContentType.NewPassword else ContentType.Password,
                KeyboardType.Password,
                imeAction = if (register) ImeAction.Next else ImeAction.Done,
                onDone = ::submit,
                visual = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = { TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "Ẩn" else "Hiện") } },
            )
            if (register) {
                Field(
                    phone, { phone = it }, "Số điện thoại (không bắt buộc)", errors["phone"], ContentType.PhoneNumber, KeyboardType.Phone,
                    imeAction = ImeAction.Done, onDone = ::submit,
                )
            }
            serverError?.let {
                Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = ::submit, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (register) "Tạo tài khoản" else "Đăng nhập")
            }
            Text(
                "hoặc",
                Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf("google" to "Tiếp tục với Google", "facebook" to "Tiếp tục với Facebook").forEach { (provider, label) ->
                OutlinedButton(
                    onClick = {
                        serverError = null
                        runCatching { uri.openUri(Api.oauthUrl(provider)) }.onFailure { serverError = "Không mở được trình duyệt trên máy." }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(label) }
            }
            TextButton(onClick = { nav.replace(if (register) "login" else "register") }, Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (register) "Đã có tài khoản? Đăng nhập" else "Chưa có tài khoản? Tạo tài khoản")
            }
        }
    }
}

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
    trailing: (@Composable () -> Unit)? = null,
    cap: KeyboardCapitalization = KeyboardCapitalization.None,
    lines: Int = 1,
) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth().semantics { if (type != null) contentType = type },
    label = { Text(label) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = lines == 1,
    minLines = lines,
    visualTransformation = visual,
    trailingIcon = trailing,
    keyboardOptions = KeyboardOptions(capitalization = cap, keyboardType = keyboard, imeAction = imeAction),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
)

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
    var email by rememberSaveable { mutableStateOf(profile.email) }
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
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) put("email", "Email chưa đúng định dạng, ví dụ ten@gmail.com.")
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
                Api.updateProfile(username.trim(), email.trim(), phone.takeIf { it.isNotBlank() }?.let(::toE164), avatar)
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
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            Avatar(avatar, username, Modifier.size(96.dp))
            if (uploading) CircularProgressIndicator()
        }
        TextButton(
            onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !busy && !uploading,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text(if (uploading) "Đang tải ảnh…" else "Đổi ảnh đại diện") }
        Field(username, { username = it }, "Tên hiển thị", errors["username"], ContentType.Username, cap = KeyboardCapitalization.Words)
        Field(email, { email = it }, "Email", errors["email"], ContentType.EmailAddress, KeyboardType.Email)
        Field(
            phone, { phone = it }, "Số điện thoại", errors["phone"], ContentType.PhoneNumber, KeyboardType.Phone,
            imeAction = ImeAction.Done, onDone = ::submit,
        )
        serverError?.let {
            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = ::submit, enabled = !busy && !uploading, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Lưu thay đổi")
        }
        TextButton(
            onClick = { confirmDelete = true },
            enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp),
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
                    Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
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
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        TextButton(onClick = { nav.tab("search/" + Uri.encode(entry.keyword)) }) { Text(entry.keyword) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !Local.busy, onClick = { editing = entry; keyword = entry.keyword }) { Text("Sửa") }
                            TextButton(enabled = !Local.busy, onClick = { deleting = entry }) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            } else if (Local.session == null && Local.keywords.isNotEmpty()) {
                item { SectionTitle("Từ khoá đã tìm") }
                item {
                    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Local.keywords.forEach { k -> AssistChip(onClick = { nav.tab("search/" + Uri.encode(k)) }, label = { Text(k) }) }
                    }
                }
            }
            if (Local.viewed.isNotEmpty()) {
                item { SectionTitle("Đã xem gần đây") }
                items(Local.viewed, key = { it.kind + it.id }) { s ->
                    SavedRow(s, onClick = { nav.go("${s.kind}/${s.id}") }) {
                        Text(
                            DateUtils.getRelativeTimeSpanString(s.at).toString(),
                            Modifier.padding(end = 12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                OutlinedTextField(value = keyword, onValueChange = { if (it.length <= 255) keyword = it }, label = { Text("Từ khoá") }, enabled = !Local.busy)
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

/** Ảnh camera ESP32 chụp (nút trên camera), server đã gửi qua AI. Chạm vào món để xem chi tiết. */
@Composable
fun ScansScreen(nav: Nav) {
    val data = rememberLoader(Local.sessionGeneration) { Api.scans() }
    // Camera chốt món liên tục (PA 1a) nên tự tải lại mỗi 3 giây, chỉ khi app đang mở trên màn hình
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(data, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(3_000)
                if (data.state != Load.Loading && !data.refreshing) data.load(refresh = true)
            }
        }
    }
    Scaffold(topBar = {
        BackBar("Camera nhận diện", nav::back) {
            TextButton(enabled = !data.refreshing, onClick = { data.load(refresh = true) }) { Text("Tải lại") }
        }
    }) { pad ->
        when (val s = data.state) {
            Load.Loading -> Loading(Modifier.fillMaxSize().padding(pad))
            is Load.Err -> ErrorState(s.message, Modifier.padding(pad)) { data.load() }
            is Load.Ok -> LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                if (s.data.isEmpty()) item {
                    EmptyState(
                        QrScanIcon, "Chưa có ảnh nào",
                        "Quét QR của chủ camera để kết nối, rồi nhấn nút chụp trên camera. Món nhận diện được sẽ hiện ở đây.",
                    )
                }
                items(s.data, key = { it.id }) { scan -> ScanRow(scan) { nav.go("food/$it") } }
            }
        }
    }
}

@Composable
private fun ScanRow(scan: ScanItem, onFood: (Long) -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
    NetImage(scan.imageUrl, Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)), "Ảnh chụp")
    Column(Modifier.padding(start = 12.dp).weight(1f)) {
        Text(
            // server trả RFC3339 theo giờ máy chủ: "2026-10-21T19:03:21+07:00" -> "2026-10-21 19:03"
            scan.createdAt.take(16).replace('T', ' ') + if (scan.fromCamera) " · Camera" else " · Tải lên",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (scan.results.isEmpty()) Text("Không nhận ra món nào", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
        scan.results.take(3).forEachIndexed { i, r ->
            Text(
                "${r.foodName} · ${(r.confidence * 100).toInt()}%",
                Modifier.fillMaxWidth().clickable { onFood(r.foodId) }.padding(vertical = 6.dp),
                style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                color = if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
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
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (admin) "Quán thêm ở đây hiện ngay cho mọi người. Thực đơn quản lý trên web admin."
                else "Biết một quán ngon chưa có trong ứng dụng? Gửi thông tin để quản trị viên xem xét và thêm vào.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Field(name, { name = it }, "Tên quán *", errors["name"], cap = KeyboardCapitalization.Words)
            LocationField(place, errors["place"]) { picking = true }
            Field(address, { address = it }, "Địa chỉ *", errors["address"], cap = KeyboardCapitalization.Sentences)
            Field(phone, { phone = it }, "Số điện thoại của quán", errors["phone"], keyboard = KeyboardType.Phone)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeField("Giờ mở cửa", open, Modifier.weight(1f)) { open = it }
                TimeField("Giờ đóng cửa", close, Modifier.weight(1f)) { close = it }
            }
            if (Local.session == null) {
                Text("Đăng nhập để gửi đề nghị kèm ảnh quán.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { nav.go("login") }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Đăng nhập") }
                return@Column
            }
            Text("Ảnh quán (không bắt buộc, ảnh đầu là ảnh bìa)", style = MaterialTheme.typography.labelLarge)
            val uploading = ImagePicker(images, { images = it }, max = 10, enabled = !busy)
            serverError?.let {
                Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = ::submit, enabled = !busy && !uploading, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (admin) "Thêm quán" else "Gửi đề nghị")
            }
        }
    }
    if (picking) {
        LocationPicker("Vị trí của quán", place, onDismiss = { picking = false }) { picked ->
            place = picked
            if (address.isBlank()) picked.address?.let { address = it }
            errors = errors - "place"
            picking = false
        }
    }
}

private fun coords(p: Place) = "%.6f, %.6f".format(Locale.US, p.lat, p.lng)

@Composable
private fun LocationField(place: Place?, error: String?, onPick: () -> Unit) = Column {
    Surface(
        onClick = onPick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Vị trí trên bản đồ *", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(place?.let { it.address ?: coords(it) } ?: "Chưa chọn", style = MaterialTheme.typography.bodyLarge)
                place?.let { Text(coords(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(if (place == null) "Chọn" else "Đổi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
    error?.let {
        Text(it, Modifier.padding(start = 16.dp, top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Ô giờ "HH:MM" chỉ đọc, chạm để mở đồng hồ 24h */
@Composable
private fun TimeField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(value, {}, Modifier.fillMaxWidth(), readOnly = true, label = { Text(label) })
        Box(Modifier.matchParentSize().clickable(onClickLabel = "Chọn $label") { open = true })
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
