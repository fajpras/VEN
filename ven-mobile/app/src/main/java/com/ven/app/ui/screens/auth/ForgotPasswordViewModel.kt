package com.ven.app.ui.screens.auth

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiHttpException
import com.ven.app.data.api.ApiLogin
import com.ven.app.data.api.ApiValidationException
import com.ven.app.data.api.ForgotOtpResult
import com.ven.app.data.api.OtpCooldownException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$".toRegex()

data class ForgotPasswordUiState(
    val email: String = "",
    val otp: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val resendCooldown: Int = 0,
    val otpRemainingSeconds: Int? = null,
    val isOtpExpired: Boolean = false,
    val isLoading: Boolean = false,
    val isResendingOtp: Boolean = false,
    val isOtpSessionInvalidOnReset: Boolean = false,
    val infoMessage: String? = null,
    val emailError: String? = null,
    val errorMessage: String? = null,
) {
    val isEmailValid: Boolean get() = EMAIL_REGEX.matches(email.trim())
    val isOtpComplete: Boolean get() = otp.length == 6
    val isPasswordStrong: Boolean get() = PasswordValidator.isStrong(newPassword)
    val isPasswordMatch: Boolean get() = newPassword == confirmPassword
    val canReset: Boolean
        get() = isPasswordStrong && confirmPassword.isNotEmpty() && isPasswordMatch &&
            !isLoading && !isResendingOtp
}

sealed interface ForgotPasswordEvent {
    data object NavigateToVerifyOtp : ForgotPasswordEvent
    data object NavigateToResetPassword : ForgotPasswordEvent
    data object NavigateBackToVerifyOtp : ForgotPasswordEvent
    data object NavigateToLogin : ForgotPasswordEvent
    data object NavigateToHome : ForgotPasswordEvent
}

class ForgotPasswordViewModel internal constructor(
    private val sendOtpRequest: suspend (String) -> Result<ForgotOtpResult>,
    private val resendOtpRequest: suspend (String) -> Result<ForgotOtpResult>,
    private val verifyOtpRequest: suspend (String, String) -> Result<Int>,
    private val resetPasswordRequest: suspend (String, String, String) -> Result<String>,
) : ViewModel() {

    constructor() : this(
        sendOtpRequest = ApiLogin::lupaKataSandi,
        resendOtpRequest = ApiLogin::kirimUlangOtpLupaKataSandi,
        verifyOtpRequest = ApiLogin::verifikasiOtpLupaKataSandi,
        resetPasswordRequest = ApiLogin::resetKataSandi,
    )

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState = _uiState.asStateFlow()

    private val _events = Channel<ForgotPasswordEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var cooldownJob: Job? = null
    private var expiryJob: Job? = null

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null, infoMessage = null) }
    }

    fun onOtpChange(value: String) {
        _uiState.update { it.copy(otp = value, errorMessage = null) }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { it.copy(newPassword = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    /**
     * Membatalkan seluruh timer OTP yang berjalan dan mereset state alur lupa kata sandi.
     */
    fun resetFlow() {
        cooldownJob?.cancel()
        expiryJob?.cancel()
        _uiState.value = ForgotPasswordUiState()
    }

    /**
     * Memvalidasi format email dan mengirim permintaan OTP reset kata sandi, memulai timer
     * cooldown/kedaluwarsa serta menavigasi ke verifikasi OTP, atau menyinkronkan cooldown server.
     */
    fun sendOtp() {
        val state = _uiState.value
        if (state.isLoading || state.isResendingOtp) return
        if (!state.isEmailValid) {
            _uiState.update {
                it.copy(
                    emailError = localizedString(R.string.register_error_email, "Format email tidak valid"),
                    errorMessage = null,
                    infoMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, emailError = null, errorMessage = null, infoMessage = null) }

            val result = sendOtpRequest(state.email)

            result.onSuccess { otpResult ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        otp = "",
                        isOtpExpired = false,
                        isOtpSessionInvalidOnReset = false,
                        infoMessage = otpResult.message,
                        emailError = null,
                        errorMessage = null,
                    )
                }
                startCooldownTimer(otpResult.cooldownDetik)
                startOtpExpiryTimer(otpResult.berlakuMenit * 60)
                _events.send(ForgotPasswordEvent.NavigateToVerifyOtp)
            }.onFailure { exception ->
                if (exception is OtpCooldownException) {
                    startCooldownTimer(exception.sisaDetik)
                }
                val apiEx = exception as? ApiValidationException
                val emailFieldErr = apiEx?.fieldError("email")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = null,
                        emailError = emailFieldErr,
                        errorMessage = if (emailFieldErr != null) {
                            null
                        } else {
                            exception.message ?: localizedString(
                                R.string.settings_email_error_send_otp,
                                "Failed to send verification code.",
                            )
                        },
                    )
                }
            }
        }
    }

    fun resendOtp() {
        resendOtp(fromResetScreen = false)
    }

    /**
     * Memproses kirim ulang OTP dari layar reset kata sandi; langsung mengarahkan kembali ke
     * layar verifikasi OTP jika masa cooldown masih berjalan.
     */
    fun resendOtpFromResetScreen() {
        val state = _uiState.value
        if (state.isLoading || state.isResendingOtp) return
        if (state.resendCooldown > 0) {
            viewModelScope.launch {
                _events.send(ForgotPasswordEvent.NavigateBackToVerifyOtp)
            }
            return
        }
        resendOtp(fromResetScreen = true)
    }

    /**
     * Mengirim ulang OTP bila tidak sedang loading dan cooldown habis, memperbarui timer
     * cooldown/kedaluwarsa, serta mengembalikan ke layar verifikasi jika dipicu dari layar reset.
     */
    private fun resendOtp(fromResetScreen: Boolean) {
        val state = _uiState.value
        val email = state.email.trim()
        if (email.isBlank() || state.resendCooldown > 0 || state.isLoading || state.isResendingOtp) return

        viewModelScope.launch {
            _uiState.update { it.copy(isResendingOtp = true, errorMessage = null, infoMessage = null) }

            val result = resendOtpRequest(email)

            result.onSuccess { otpResult ->
                val defaultInfo = localizedString(
                    R.string.verify_otp_resent_success,
                    "Kode verifikasi baru telah dikirim ke email Anda.",
                )
                _uiState.update {
                    it.copy(
                        isResendingOtp = false,
                        otp = "",
                        isOtpExpired = false,
                        isOtpSessionInvalidOnReset = false,
                        errorMessage = null,
                        infoMessage = otpResult.message.ifBlank { defaultInfo },
                    )
                }
                startCooldownTimer(otpResult.cooldownDetik)
                startOtpExpiryTimer(otpResult.berlakuMenit * 60)
                if (fromResetScreen) {
                    _events.send(ForgotPasswordEvent.NavigateBackToVerifyOtp)
                }
            }.onFailure { exception ->
                if (exception is OtpCooldownException) {
                    startCooldownTimer(exception.sisaDetik)
                }
                _uiState.update {
                    it.copy(
                        isResendingOtp = false,
                        infoMessage = null,
                        errorMessage = exception.message ?: localizedString(
                            R.string.settings_email_error_resend_otp,
                            "Failed to resend verification code.",
                        ),
                    )
                }
            }
        }
    }

    /**
     * Memverifikasi OTP 6 digit selama sesi belum kedaluwarsa, menyinkronkan sisa masa
     * berlaku OTP dari server, lalu memicu navigasi ke layar reset kata sandi.
     */
    fun verifyOtp() {
        val state = _uiState.value
        if (state.isLoading || state.isResendingOtp) return

        if (state.isOtpExpired) {
            _uiState.update {
                it.copy(
                    infoMessage = null,
                    errorMessage = localizedString(
                        R.string.verify_otp_session_expired,
                        "Sesi OTP sudah habis. Silakan kirim ulang kode.",
                    ),
                )
            }
            return
        }

        if (!state.isOtpComplete) {
            _uiState.update {
                it.copy(
                    infoMessage = null,
                    errorMessage = localizedString(R.string.error_invalid_otp, "Kode OTP harus 6 digit"),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }

            val result = verifyOtpRequest(state.email, state.otp)

            result.onSuccess { remainingSeconds ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOtpExpired = false,
                        isOtpSessionInvalidOnReset = false,
                        errorMessage = null,
                    )
                }
                startOtpExpiryTimer(remainingSeconds)
                _events.send(ForgotPasswordEvent.NavigateToResetPassword)
            }.onFailure { exception ->
                val message = exception.message?.takeIf { it.isNotBlank() } ?: localizedString(
                    R.string.error_otp_invalid,
                    "Invalid verification code.",
                )
                val expired = isExpiredOtpMessage(message)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOtpExpired = it.isOtpExpired || expired,
                        infoMessage = null,
                        errorMessage = message,
                    )
                }
            }
        }
    }

    /**
     * Mengirim kata sandi baru beserta email dan OTP terverifikasi ke server, mereset alur
     * saat sukses, atau menandai sesi OTP tidak valid/kedaluwarsa pada kegagalan validasi.
     */
    fun resetPassword(toHome: Boolean = false) {
        val state = _uiState.value
        if (!state.canReset) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = resetPasswordRequest(
                state.email,
                state.otp,
                state.newPassword,
            )

            result.onSuccess {
                resetFlow()
                _events.send(
                    if (toHome) ForgotPasswordEvent.NavigateToHome
                    else ForgotPasswordEvent.NavigateToLogin
                )
            }.onFailure { exception ->
                val message = exception.message?.takeIf { it.isNotBlank() } ?: localizedString(
                    R.string.error_generic_unexpected,
                    "Failed to reset password.",
                )
                val isOtpSessionError = (exception as? ApiHttpException)?.statusCode == 422 ||
                    isOtpErrorMessage(message)
                val expired = isExpiredOtpMessage(message)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOtpSessionInvalidOnReset = isOtpSessionError,
                        isOtpExpired = it.isOtpExpired || expired,
                        errorMessage = message,
                    )
                }
            }
        }
    }

    /**
     * Menjalankan hitung mundur cooldown kirim ulang OTP per detik sesuai durasi `seconds`.
     */
    private fun startCooldownTimer(seconds: Int = 60) {
        cooldownJob?.cancel()
        val initial = seconds.coerceAtLeast(0)
        _uiState.update { it.copy(resendCooldown = initial) }
        if (initial <= 0) return

        cooldownJob = viewModelScope.launch {
            while (_uiState.value.resendCooldown > 0) {
                delay(1_000L)
                _uiState.update { it.copy(resendCooldown = (it.resendCooldown - 1).coerceAtLeast(0)) }
            }
        }
    }

    /**
     * Menjalankan hitung mundur masa berlaku OTP per detik dan menandai `isOtpExpired` saat habis.
     */
    private fun startOtpExpiryTimer(seconds: Int) {
        expiryJob?.cancel()
        val initial = seconds.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                otpRemainingSeconds = initial,
                isOtpExpired = initial <= 0,
            )
        }
        if (initial <= 0) return

        expiryJob = viewModelScope.launch {
            while ((_uiState.value.otpRemainingSeconds ?: 0) > 0) {
                delay(1_000L)
                _uiState.update { current ->
                    val next = ((current.otpRemainingSeconds ?: 0) - 1).coerceAtLeast(0)
                    current.copy(
                        otpRemainingSeconds = next,
                        isOtpExpired = next <= 0,
                    )
                }
            }
        }
    }

    private fun isExpiredOtpMessage(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("kedaluwarsa") ||
            lower.contains("expired") ||
            lower.contains("habis")
    }

    private fun isOtpErrorMessage(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("otp") ||
            lower.contains("kode") ||
            lower.contains("code") ||
            isExpiredOtpMessage(message)
    }

    private fun localizedString(@StringRes id: Int, fallback: String): String =
        runCatching { AppStrings.get(id).ifBlank { fallback } }.getOrDefault(fallback)

    override fun onCleared() {
        super.onCleared()
        cooldownJob?.cancel()
        expiryJob?.cancel()
    }
}
