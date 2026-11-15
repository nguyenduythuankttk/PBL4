package com.pbl4.food.v2.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.ErrorMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** "minhanh@gmail.com" -> "m•••@gmail.com" (Trang 19, không lộ đủ địa chỉ trên màn). */
fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 0) return email
    return email.first() + "•••" + email.substring(at)
}

/**
 * Email có đúng dạng "a@b.c" không (bỏ khoảng trắng đầu/cuối). Server kiểm `binding:"email"` và trả 400 với câu lỗi
 * kỹ thuật (app chỉ hiện được câu chung) -> app kiểm trước để báo đúng "Email chưa đúng định dạng.".
 */
fun looksLikeEmail(email: String): Boolean = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""").matches(email.trim())

/** Kiểm tra form đăng ký theo đúng ràng buộc server (username ≥ 3, email, mật khẩu 6–72 byte). Trả câu lỗi hoặc null. */
fun validateRegister(name: String, email: String, password: String): Int? = when {
    name.trim().length < 3 -> R.string.register_name_short
    !looksLikeEmail(email) -> R.string.register_email_invalid
    password.length < 6 -> R.string.register_password_short
    password.toByteArray().size > 72 -> R.string.error_password_too_long
    else -> null
}

/** Trạng thái Trang 18 / 19. [otpEmail] khác null = đã gửi mã, đang ở Trang 19. [secondsLeft] = chờ gửi lại (60 giây). */
data class OtpFlowState(
    val busy: Boolean = false,
    val errorRes: Int? = null,
    val otpEmail: String? = null,
    val secondsLeft: Int = 0,
    val done: Boolean = false,
)

/**
 * Luồng có mã OTP: gửi mã -> Trang 19 nhập 6 số -> xác nhận. Dùng chung cho Đăng ký (POST /auth/register/otp +
 * /auth/register) và Đổi email (POST /users/me/email/otp + /users/me/email), khác nhau ở [send] và [verify].
 */
abstract class OtpFlowViewModel : ViewModel() {
    private val _state = MutableStateFlow(OtpFlowState())
    val state: StateFlow<OtpFlowState> = _state.asStateFlow()
    private var timer: Job? = null

    protected abstract suspend fun send(email: String)
    protected abstract suspend fun verify(email: String, otp: String)

    protected fun startSend(email: String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, errorRes = null) }
        viewModelScope.launch {
            try {
                send(email)
                _state.update { it.copy(busy = false, otpEmail = email) }
                startTimer()
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, errorRes = ErrorMessages.of(e)) }
            }
        }
    }

    fun resend() {
        val email = _state.value.otpEmail ?: return
        if (_state.value.secondsLeft > 0) return
        startSend(email)
    }

    fun submit(otp: String) {
        val email = _state.value.otpEmail ?: return
        if (_state.value.busy) return
        if (otp.length != 6) {
            _state.update { it.copy(errorRes = R.string.otp_need_six) }
            return
        }
        _state.update { it.copy(busy = true, errorRes = null) }
        viewModelScope.launch {
            try {
                verify(email, otp)
                _state.update { it.copy(busy = false, done = true) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, errorRes = ErrorMessages.of(e)) }
            }
        }
    }

    /** Quay lại từ Trang 19 về form (sửa email). */
    fun backToForm() {
        timer?.cancel()
        _state.value = OtpFlowState()
    }

    fun showError(res: Int) = _state.update { it.copy(errorRes = res) }

    private fun startTimer() {
        timer?.cancel()
        timer = viewModelScope.launch {
            for (s in RESEND_SECONDS downTo 0) {
                _state.update { it.copy(secondsLeft = s) }
                if (s > 0) delay(1_000)
            }
        }
    }

    companion object {
        /** Server cho xin mã mới sau 1 phút (Server/internal/auth/otp.go otpResendAfter). */
        const val RESEND_SECONDS = 60
    }
}

/** Đăng ký (Trang 18 -> 19). Thành công: server trả token, app vào thẳng (session đổi). */
class RegisterViewModel : OtpFlowViewModel() {
    private var name = ""
    private var password = ""

    fun start(name: String, email: String, password: String) {
        validateRegister(name, email, password)?.let { showError(it); return }
        this.name = name.trim()
        this.password = password
        startSend(email.trim())
    }

    override suspend fun send(email: String) = AppGraph.auth.sendRegisterOtp(email)
    override suspend fun verify(email: String, otp: String) = AppGraph.auth.register(name, email, password, otp)
}

/** Đổi email (Trang 15 -> hộp nhập email mới -> Trang 19). */
class EmailChangeViewModel : OtpFlowViewModel() {
    fun start(newEmail: String) {
        if (!looksLikeEmail(newEmail)) {
            showError(R.string.register_email_invalid)
            return
        }
        startSend(newEmail.trim())
    }

    override suspend fun send(email: String) = AppGraph.account.sendEmailOtp(email)
    override suspend fun verify(email: String, otp: String) = AppGraph.account.changeEmail(email, otp)
}
