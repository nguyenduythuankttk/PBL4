package com.pbl4.food.v2.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.BumpTextLink
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Quên mật khẩu (mockup bump-man-thieu-3.png màn trái): header ← "Quên mật khẩu"; ổ khóa vàng nghệ 0,34W; câu
 * "Nhập email để nhận mã"; ô Email (phong bì); nút "Gửi mã"; link "Quay lại đăng nhập".
 * Server CHƯA có API quên mật khẩu (Cần backend) -> [onSend] ở app thật báo "chưa có".
 * Khối nội dung dồn lên trên như mockup (đáy link ≈ 0,68H), không trải tới đáy như Trang 14.
 */
@Composable
fun ForgotPasswordScreen(busy: Boolean, errorRes: Int?, onBack: () -> Unit, onSend: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    var email by rememberSaveable { mutableStateOf("") }
    AuthScaffold(R.string.forgot_title, onBack, modifier) { w ->
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(w * 0.065f),
        ) {
            Spacer(Modifier.height(w * 0.06f))
            ColorIcon(BumpIcons.Lock, w * 0.34f, fill = c.turmeric)
            Text(
                stringResource(R.string.forgot_body),
                style = scaled(BumpScale.row(), FontWeight.SemiBold),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            BumpTextField(
                email, { email = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.login_email),
                icon = BumpIcons.Mail, iconFill = MailCream,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend(email) }), seed = 171,
            )
            ErrorLine(errorRes)
            BumpButton(stringResource(R.string.settings_send_code), { if (!busy) onSend(email) }, Modifier.fillMaxWidth())
            BumpTextLink(stringResource(R.string.forgot_back_login), onBack)
        }
        Spacer(Modifier.height(androidx.compose.ui.unit.Dp(1f))) // AuthScaffold xếp SpaceBetween: khối trên dồn lên đầu
    }
}

@Preview(name = "Quên mật khẩu 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun ForgotPreview() = BumpTheme { ForgotPasswordScreen(false, null, {}, {}) }
