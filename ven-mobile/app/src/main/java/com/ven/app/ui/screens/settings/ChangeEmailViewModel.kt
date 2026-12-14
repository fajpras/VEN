package com.ven.app.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiProfil
import com.ven.app.data.api.ApiValidationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ChangeEmailUiState(
    val emailBaru: String = "",
    val kataSandi: String = "",
    val konfirmasiKataSandi: String = "",
    val otp: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val otpError: String? = null,
    val infoMessage: String? = null,
    val isOtpSent: Boolean = false,
    val isSuccess: Boolean = false,
) {
    val isFormValid: Boolean
        get() = emailBaru.isNotBlank() &&
                kataSandi.isNotBlank() &&
                kataSandi == konfirmasiKataSandi &&
                !isLoading
}

/**
 * Mengganti email pengguna melalui alur dua langkah:
 * 1. POST /api/profil/email/kirim-otp (kirim OTP ke email baru).
 * 2. PUT  /api/profil/email (verifikasi OTP + simpan email baru).
 */
class ChangeEmailViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ChangeEmailUiState())
    val uiState = _uiState.asStateFlow()

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(emailBaru = value, emailError = null, errorMessage = null) }

    fun onKataSandiChange(value: String) =
        _uiState.update { it.copy(kataSandi = value, passwordError = null, confirmPasswordError = null, errorMessage = null) }

    fun onKonfirmasiChange(value: String) =
        _uiState.update { it.copy(konfirmasiKataSandi = value, confirmPasswordError = null, errorMessage = null) }

    fun onOtpChange(value: String) =
        _uiState.update { it.copy(otp = value, otpError = null, errorMessage = null) }

    /** Reset flag agar navigasi ke layar OTP tidak terpicu berulang. */
    fun onOtpConsumed() =
        _uiState.update { it.copy(isOtpSent = false) }

    /** Reset seluruh state setelah alur ganti email selesai. */
    fun resetState() {
        _uiState.value = ChangeEmailUiState()
    }

    /** Langkah 1: kirim OTP ke email baru. */
    fun kirimOtp() {
        val state = _uiState.value
        if (state.emailBaru.isBlank()) {
            _uiState.update {
                it.copy(emailError = AppStrings.get(R.string.error_email_required), errorMessage = null, infoMessage = null)
            }
            return
        }
        if (state.kataSandi.isBlank()) {
            _uiState.update {
                it.copy(passwordError = AppStrings.get(R.string.error_password_required), errorMessage = null, infoMessage = null)
            }
            return
        }
        if (state.kataSandi != state.konfirmasiKataSandi) {
            _uiState.update {
                it.copy(
                    confirmPasswordError = AppStrings.get(R.string.register_error_confirm),
                    errorMessage = null,
                    infoMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    infoMessage = null,
                )
            }

            val result = ApiProfil.kirimOtpGantiEmail(
                emailBaru = state.emailBaru,
                kataSandi = state.kataSandi,
            )

            result.onSuccess { message ->
                _uiState.update {
                    it.copy(isLoading = false, isOtpSent = true, infoMessage = message, errorMessage = null)
                }
            }.onFailure { exception ->
                applyApiError(exception, AppStrings.get(R.string.settings_email_error_send_otp))
            }
        }
    }

    /**
     * Mengirim ulang OTP ganti email ke `emailBaru` menggunakan kredensial di state saat tidak loading.
     */
    fun kirimUlangOtp() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = ApiProfil.kirimOtpGantiEmail(
                emailBaru = _uiState.value.emailBaru,
                kataSandi = _uiState.value.kataSandi,
            )
            result.onSuccess { message ->
                _uiState.update { it.copy(isLoading = false, infoMessage = message, errorMessage = null) }
            }.onFailure { exception ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = null,
                        errorMessage = exception.message ?: AppStrings.get(R.string.settings_email_error_resend_otp),
                    )
                }
            }
        }
    }

    /** Langkah 2: verifikasi OTP + simpan email baru. */
    fun gantiEmail() {
        val state = _uiState.value
        if (state.otp.trim().length < 6) {
            val msg = AppStrings.get(R.string.settings_otp_error_length)
            _uiState.update {
                it.copy(
                    infoMessage = null,
                    otpError = msg,
                    errorMessage = msg,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, otpError = null, infoMessage = null) }

            val result = ApiProfil.gantiEmail(
                emailBaru = state.emailBaru,
                otp = state.otp,
            )

            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSuccess = true) }
            }.onFailure { exception ->
                applyApiError(exception, AppStrings.get(R.string.settings_email_error_update))
            }
        }
    }

    /**
     * Memetakan error API/validasi ke error field (`email`, `kata_sandi`, `otp`) atau menetapkan
     * `errorMessage` umum apabila error bukan berasal dari field email/kata sandi.
     */
    private fun applyApiError(exception: Throwable, fallback: String) {
        val apiEx = exception as? ApiValidationException
        val emailErr = apiEx?.fieldError("email_baru", "email")
        val pwdErr = apiEx?.fieldError("kata_sandi", "password", "kata_sandi_saat_ini")
        val otpErr = apiEx?.fieldError("otp", "kode_otp")
        val hasFieldErr = emailErr != null || pwdErr != null || otpErr != null
        val generalMsg = exception.message?.takeIf { it.isNotBlank() } ?: fallback

        _uiState.update {
            it.copy(
                isLoading = false,
                infoMessage = null,
                emailError = emailErr,
                passwordError = pwdErr,
                otpError = otpErr,
                errorMessage = if (hasFieldErr && otpErr == null) null else (otpErr ?: generalMsg),
            )
        }
    }
}
