package com.pbl4.food.v2.ui.auth

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpLogo
import com.pbl4.food.v2.ui.components.BumpOutlineButton
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.BumpTextLink
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.OutlinedText
import com.pbl4.food.v2.ui.components.SystemBarIcons
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.random.Random

// ======================= Trang 13 — Màn chào =======================

/**
 * Trang 13 — Màn chào (mockup bump-dot-D.png, khung trái): nền ảnh graffiti; 2 tờ giấy kem chồng lệch; logo S
 * 0,62 bề ngang thẻ; chữ BUMP graffiti là ảnh; 3 nút ngôn ngữ, ngôn ngữ đang
 * dùng nền vàng nghệ. Bấm 1 ngôn ngữ = chọn + đi tiếp. Chỉ hiện lần đầu mở app (người dùng chốt 13/11).
 */
@Composable
fun WelcomeScreen(currentLang: String, onChoose: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    SystemBarIcons(darkStatusIcons = false, darkNavigationIcons = false)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(c.indigo),
        contentAlignment = Alignment.Center,
    ) {
        val w = maxWidth
        // TODO(asset): bg_graffiti tạm cắt từ bump-huy-hieu.png (chờ asset-bg-graffiti.png)
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.bg_graffiti), contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        val cardW = (w * 0.8f).coerceIn(250.dp, 400.dp)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.systemBarsPadding().padding(vertical = 24.dp)) {
            // tờ giấy phía sau, nghiêng
            Box(
                Modifier
                    .width(cardW)
                    .height(cardW * 1.45f)
                    .rotate(-4f)
                    .background(c.paper)
                    .handBorder(c.ink, androidx.compose.ui.graphics.RectangleShape, seed = 131, width = 2.dp),
            )
            Column(
                Modifier
                    .width(cardW)
                    .rotate(1f)
                    .background(c.paper)
                    .paperGrain(c.ink, seed = 132)
                    .handBorder(c.ink, androidx.compose.ui.graphics.RectangleShape, seed = 133, width = 2.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = cardW * 0.1f, vertical = cardW * 0.08f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BumpLogo(cardW * 0.62f)
                // chữ BUMP graffiti: ảnh wordmark_bump (TODO(asset): tạm cắt từ màn chào mockup)
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(R.drawable.wordmark_bump), contentDescription = stringResource(R.string.app_name), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth, 
                    modifier = Modifier.width(cardW * 0.78f).rotate(-4f),
                )
                LanguageOption(R.string.lang_vi, "vi", currentLang, onChoose)
                LanguageOption(R.string.lang_en, "en", currentLang, onChoose)
                LanguageOption(R.string.lang_ja, "ja", currentLang, onChoose)
            }
        }
    }
}

@Composable
private fun LanguageOption(label: Int, code: String, current: String, onChoose: (String) -> Unit) {
    val text = stringResource(label)
    if (code == current) BumpButton(text, { onChoose(code) }, Modifier.fillMaxWidth())
    else BumpOutlineButton(text, { onChoose(code) }, Modifier.fillMaxWidth())
}

// ======================= Trang 18 — Đăng ký =======================

/**
 * Trang 18 — Đăng ký (mockup bump-dot-E.png, khung phải): header ← "Đăng ký"; logo S 0,4W; 3 ô Tên / Email / Mật khẩu;
 * nút "Đăng ký" vàng nghệ; nút Google (chưa chạy, người dùng chốt 13/11); "Đăng nhập" gạch chân.
 * Bấm "Đăng ký" = gửi mã tới email rồi sang Trang 19.
 */
@Composable
fun RegisterScreen(
    busy: Boolean,
    errorRes: Int?,
    onBack: () -> Unit,
    onRegister: (name: String, email: String, password: String) -> Unit,
    onGoogle: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    AuthScaffold(R.string.register_title, onBack, modifier) { w ->
        BumpLogo((w * 0.45f).coerceIn(120.dp, 210.dp))
        BumpTextField(
            name, { name = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.register_name),
            icon = BumpIcons.Person, iconTint = BumpTheme.colors.turmeric,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), seed = 181,
        )
        BumpTextField(
            email, { email = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.login_email),
            icon = BumpIcons.Mail,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next), seed = 182,
        )
        BumpTextField(
            password, { password = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.login_password),
            icon = BumpIcons.Lock, iconTint = BumpTheme.colors.turmeric,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onRegister(name, email, password) }),
            visualTransformation = PasswordVisualTransformation(), seed = 183,
        )
        ErrorLine(errorRes)
        if (busy) CircularProgressIndicator(color = BumpTheme.colors.turmeric)
        else BumpButton(stringResource(R.string.register_button), { onRegister(name, email, password) }, Modifier.fillMaxWidth())
        BumpOutlineButton(stringResource(R.string.login_google), onGoogle, Modifier.fillMaxWidth())
        BumpTextLink(stringResource(R.string.login_button), onLogin)
    }
}

// ======================= Trang 19 — Xác thực email (OTP) =======================

/**
 * Trang 19 — Xác thực email (mockup bump-trang-19.png): header ← "Xác thực"; tranh phong bì 0,6W (ảnh, tạm cắt từ
 * mockup); email che bớt "m•••@gmail.com"; 6 ô số, ô đang nhập viền vàng nghệ; nút "Xác nhận"; đồng hồ đếm 60 giây,
 * hết giờ thành "Gửi lại mã". Dùng cho Đăng ký và Đổi email.
 */
@Composable
fun OtpScreen(
    email: String,
    busy: Boolean,
    errorRes: Int?,
    secondsLeft: Int,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    var code by rememberSaveable { mutableStateOf("") }
    AuthScaffold(R.string.otp_title, onBack, modifier) { w ->
        // TODO(asset): tranh phong bì tạm cắt từ bump-trang-19.png
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.illus_envelope), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.FillWidth, 
            modifier = Modifier.width((w * 0.6f).coerceIn(170.dp, 290.dp)),
        )
        Text(maskEmail(email), style = BumpTheme.typography.title.copy(fontSize = 26.sp, lineHeight = 32.sp), color = c.ink)
        OtpBoxes(code, { if (it.length <= 6 && it.all(Char::isDigit)) code = it; if (it.length == 6) onSubmit(it) }, min((w * 0.13f).coerceIn(36.dp, 60.dp), (w - max(w * 0.08f, 20.dp) * 2 - 40.dp) / 6))
        ErrorLine(errorRes)
        if (busy) CircularProgressIndicator(color = c.turmeric)
        else BumpButton(stringResource(R.string.otp_confirm), { onSubmit(code) }, Modifier.fillMaxWidth())
        if (secondsLeft > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(BumpIcons.Clock), contentDescription = null, tint = c.ink.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.otp_timer, secondsLeft / 60, secondsLeft % 60),
                    style = BumpTheme.typography.title,
                    color = c.ink.copy(alpha = 0.6f),
                )
            }
        } else {
            BumpTextLink(stringResource(R.string.otp_resend), onResend)
        }
    }
}

/** 6 ô số: 1 ô nhập ẩn phía sau, vẽ 6 ô viền mực; ô đang nhập viền vàng nghệ dày hơn. Bàn phím số. */
@Composable
private fun OtpBoxes(code: String, onChange: (String) -> Unit, box: Dp) {
    val c = BumpTheme.colors
    val description = stringResource(R.string.cd_otp_input)
    BasicTextField(
        value = code,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        modifier = Modifier.semantics { contentDescription = description },
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(6) { i ->
                    val active = i == code.length.coerceAtMost(5)
                    val shape = BumpTheme.shapes.small
                    Box(
                        Modifier
                            .size(width = box, height = box * 1.15f)
                            .clip(shape)
                            .background(c.paper)
                            .handBorder(if (active) c.turmeric else c.ink, shape, seed = 190 + i, width = if (active) 3.dp else 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(i)?.toString() ?: "", style = BumpTheme.typography.display.copy(fontSize = (box.value * 0.6f).sp), color = c.ink)
                    }
                }
            }
        },
    )
}

// ======================= dùng chung trong cụm đăng nhập =======================

/** Khung chung Trang 14 / 18 / 19: header ← + tiêu đề, nền kem, nội dung giữa màn cuộn được, đẩy lên khi có bàn phím. */
@Composable
internal fun AuthScaffold(title: Int, onBack: () -> Unit, modifier: Modifier = Modifier, content: @Composable (Dp) -> Unit) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.08f, 20.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                )
            },
        ) { inner ->
            BoxWithConstraints(Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 141)) {
                Column(
                    Modifier
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .padding(horizontal = side, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { content(w) }
            }
        }
    }
}

@Composable
internal fun ErrorLine(errorRes: Int?) {
    errorRes?.let {
        Text(stringResource(it), style = BumpTheme.typography.label, color = BumpTheme.colors.brick, textAlign = TextAlign.Center)
    }
}

// ---------- @Preview ----------

@Preview(name = "13 · Màn chào 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun WelcomePreview() = BumpTheme { WelcomeScreen("vi", {}) }

@Preview(name = "13 · Màn chào nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun WelcomePreviewSmall() = BumpTheme { WelcomeScreen("vi", {}) }

@Preview(name = "18 · Đăng ký 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun RegisterPreview() = BumpTheme { RegisterScreen(false, null, {}, { _, _, _ -> }, {}, {}) }

@Preview(name = "18 · Đăng ký lỗi, cỡ chữ 1,3", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun RegisterPreviewFont() = BumpTheme { RegisterScreen(false, R.string.error_email_in_use, {}, { _, _, _ -> }, {}, {}) }

@Preview(name = "18 · Đăng ký nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun RegisterPreviewSmall() = BumpTheme { RegisterScreen(false, null, {}, { _, _, _ -> }, {}, {}) }

@Preview(name = "19 · OTP 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun OtpPreview() = BumpTheme { OtpScreen("minhanh@gmail.com", false, null, 45, {}, {}, {}) }

@Preview(name = "19 · OTP hết giờ, sai mã · 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun OtpPreviewSmall() = BumpTheme { OtpScreen("minhanh@gmail.com", false, R.string.error_otp_invalid, 0, {}, {}, {}) }

@Preview(name = "19 · OTP tiếng Nhật", locale = "ja", widthDp = 393, heightDp = 852)
@Composable
private fun OtpPreviewJa() = BumpTheme { OtpScreen("minhanh@gmail.com", false, null, 45, {}, {}, {}) }
