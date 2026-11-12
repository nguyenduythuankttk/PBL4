package com.pbl4.food.v2.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.ErrorMessages
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.SystemBarIcons
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Trạng thái màn đăng nhập. [errorRes] = câu lỗi (strings_app.xml) hoặc null. */
data class LoginUiState(val busy: Boolean = false, val errorRes: Int? = null)

class LoginViewModel : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun login(email: String, password: String) {
        if (_state.value.busy) return
        if (email.isBlank() || password.isBlank()) {
            _state.value = LoginUiState(errorRes = R.string.login_missing)
            return
        }
        _state.value = LoginUiState(busy = true)
        viewModelScope.launch {
            _state.value = try {
                AppGraph.auth.login(email, password) // thành công: session đổi, app tự rời màn này
                LoginUiState()
            } catch (e: Exception) {
                LoginUiState(errorRes = ErrorMessages.of(e))
            }
        }
    }
}

/**
 * Màn đăng nhập (email + mật khẩu, POST /auth/login). CHƯA CÓ MOCKUP (đợt D): tự suy theo spec — nền kem, tên app,
 * 2 ô nhập viền đen mực không chữ gợi ý dài, nút chính vàng nghệ ≤ 2 từ. Dòng nhỏ dưới cùng ghi địa chỉ máy chủ
 * app đang gọi (API_URL lúc build) để người test biết đã build đúng IP chưa.
 * Bản tạm cho demo: đăng nhập bằng tài khoản CHỦ camera thì thấy được scan của camera đó (chưa có màn quét QR).
 */
@Composable
fun LoginScreen(
    state: LoginUiState,
    serverUrl: String,
    onLogin: (email: String, password: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    SystemBarIcons(darkStatusIcons = true, darkNavigationIcons = true) // nền kem: icon hệ thống màu tối
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.ink, unfocusedTextColor = c.ink,
        focusedBorderColor = c.ink, unfocusedBorderColor = c.ink,
        focusedLabelColor = c.ink, unfocusedLabelColor = c.moss,
        cursorColor = c.ink,
        focusedContainerColor = c.paper, unfocusedContainerColor = c.paper,
    )
    Column(
        modifier
            .fillMaxSize()
            .background(c.paper)
            .paperGrain(c.ink)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = BumpTheme.typography.display, color = c.moss)
        Text(stringResource(R.string.login_title), style = BumpTheme.typography.title, color = c.ink)
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(stringResource(R.string.login_email)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            colors = fieldColors,
            shape = BumpTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.login_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onLogin(email, password) }),
            colors = fieldColors,
            shape = BumpTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
        state.errorRes?.let {
            Text(stringResource(it), style = BumpTheme.typography.label, color = c.brick, textAlign = TextAlign.Center)
        }
        if (state.busy) {
            CircularProgressIndicator(color = c.turmeric)
        } else {
            BumpButton(stringResource(R.string.login_button), { onLogin(email, password) }, Modifier.fillMaxWidth())
        }
        Text(stringResource(R.string.login_server, serverUrl), style = BumpTheme.typography.caption, color = c.moss)
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun LoginPreview() {
    BumpTheme { LoginScreen(LoginUiState(errorRes = R.string.error_invalid_login), "http://192.168.1.19:8080", { _, _ -> }) }
}
