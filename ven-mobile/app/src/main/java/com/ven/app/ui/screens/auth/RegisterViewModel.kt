package com.ven.app.ui.screens.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiRegister
import com.ven.app.data.api.ApiValidationException
import com.ven.app.data.api.SessionManager
import com.ven.app.data.api.models.AuthData
import com.ven.app.util.FcmTokenManager
import com.ven.app.util.GoogleAuthHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PasswordRule(val label: String, val isMet: Boolean)

object PasswordValidator {

    private const val MIN_LENGTH = 8

    /**
     * Mengevaluasi kata sandi terhadap lima aturan kekuatan (panjang minimal, huruf besar,
     * huruf kecil, angka, dan simbol).
     */
    fun rules(password: String): List<PasswordRule> = listOf(
        PasswordRule(AppStrings.get(R.string.auth_password_rule_min_length, MIN_LENGTH), password.length >= MIN_LENGTH),
        PasswordRule(AppStrings.get(R.string.auth_password_rule_uppercase), password.any { it.isUpperCase() }),
        PasswordRule(AppStrings.get(R.string.auth_password_rule_lowercase), password.any { it.isLowerCase() }),
        PasswordRule(AppStrings.get(R.string.auth_password_rule_digit), password.any { it.isDigit() }),
        PasswordRule(AppStrings.get(R.string.auth_password_rule_symbol), password.any { !it.isLetterOrDigit() }),
    )

    fun isStrong(password: String): Boolean = rules(password).all { it.isMet }
}

private val EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$".toRegex()
private val USERNAME_REGEX = "^[A-Za-z0-9._]{3,30}\$".toRegex()

data class RegisterUiState(
    val email: String = "",
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val otp: String = "",
    val isOtpDialogOpen: Boolean = false,
    val isLoading: Boolean = false,
    val isSendingOtp: Boolean = false,
    val resendCooldown: Int = 0,
    val emailError: String? = null,
    val usernameError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val otpError: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val showSignInAction: Boolean = false,
) {
    val isEmailValid: Boolean get() = EMAIL_REGEX.matches(email.trim())
    val isUsernameValid: Boolean get() = USERNAME_REGEX.matches(username.trim())
    val isPasswordStrong: Boolean get() = PasswordValidator.isStrong(password)
    val isPasswordMatch: Boolean get() = password == confirmPassword

    val canSubmit: Boolean
        get() = isEmailValid && isUsernameValid && isPasswordStrong &&
                confirmPassword.isNotEmpty() && isPasswordMatch && !isLoading
}

sealed interface RegisterEvent {
    data object NavigateToOnboarding : RegisterEvent
    data object NavigateToHome : RegisterEvent
}

class RegisterViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState = _uiState.asStateFlow()

    private val _events = Channel<RegisterEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var cooldownJob: Job? = null

    override fun onCleared() {
        cooldownJob?.cancel()
        super.onCleared()
    }

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null, showSignInAction = false) }

    fun onUsernameChange(value: String) =
        _uiState.update { it.copy(username = value.take(30), usernameError = null, errorMessage = null, showSignInAction = false) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null, showSignInAction = false) }

    fun onConfirmPasswordChange(value: String) =
        _uiState.update { it.copy(confirmPassword = value, confirmPasswordError = null, errorMessage = null, showSignInAction = false) }

    fun onOtpChange(value: String) =
        _uiState.update { it.copy(otp = value, otpError = null, errorMessage = null) }

    fun dismissOtpDialog() =
        _uiState.update { it.copy(isOtpDialogOpen = false, otp = "", otpError = null, errorMessage = null) }

    /**
     * Memetakan error API/validasi ke error per field atau pesan umum; menutup dialog OTP
     * jika `closeOtpDialogOnFieldError` aktif dan error berasal dari field form utama.
     */
    private fun applyApiError(
        exception: Throwable,
        fallbackRes: Int,
        closeOtpDialogOnFieldError: Boolean = false,
    ) {
        val apiEx = exception as? ApiValidationException
        val emailErr = apiEx?.fieldError("email")
        val usernameErr = apiEx?.fieldError("nama_panggilan", "username", "nama")
        val passwordErr = apiEx?.fieldError("kata_sandi", "password")
        val otpErr = apiEx?.fieldError("otp")
        val hasFormFieldError = emailErr != null || usernameErr != null || passwordErr != null
        val fallbackMsg = AppStrings.get(fallbackRes).ifBlank { exception.message.orEmpty() }
        val generalMsg = when {
            hasFormFieldError || otpErr != null -> null
            else -> exception.message?.takeIf { it.isNotBlank() } ?: fallbackMsg
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isSendingOtp = false,
                isOtpDialogOpen = if (closeOtpDialogOnFieldError && hasFormFieldError) false else it.isOtpDialogOpen,
                emailError = emailErr ?: it.emailError,
                usernameError = usernameErr ?: it.usernameError,
                passwordError = passwordErr ?: it.passwordError,
                otpError = otpErr ?: it.otpError,
                errorMessage = generalMsg,
            )
        }
    }

    /** Langkah 1: Validasi form lalu kirim OTP ke email */
    fun requestOtpAndOpenDialog() {
        val state = _uiState.value
        val emailErr = when {
            state.email.isBlank() -> AppStrings.get(R.string.error_email_required)
            !state.isEmailValid -> AppStrings.get(R.string.register_error_email)
            else -> null
        }
        val usernameErr = when {
            state.username.isBlank() -> AppStrings.get(R.string.error_username_required)
            !state.isUsernameValid -> AppStrings.get(R.string.register_error_username)
            else -> null
        }
        val passwordErr = when {
            state.password.isBlank() -> AppStrings.get(R.string.error_password_required)
            !state.isPasswordStrong -> AppStrings.get(R.string.settings_change_password_helper)
            else -> null
        }
        val confirmErr = when {
            state.confirmPassword.isBlank() -> AppStrings.get(R.string.error_confirm_password_required)
            !state.isPasswordMatch -> AppStrings.get(R.string.register_error_confirm)
            else -> null
        }
        if (emailErr != null || usernameErr != null || passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    emailError = emailErr,
                    usernameError = usernameErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr,
                    errorMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    emailError = null,
                    usernameError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    otpError = null,
                    errorMessage = null,
                    infoMessage = null,
                )
            }

            val result = ApiRegister.kirimOtp(state.email)

            result.onSuccess { message ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOtpDialogOpen = true,
                        infoMessage = message.ifBlank { null },
                    )
                }
            }.onFailure { exception ->
                applyApiError(exception, R.string.error_send_otp_failed)
            }
        }
    }

    /** Kirim ulang OTP dari dalam dialog dengan cooldown 60 detik */
    fun resendOtp() {
        val email = _uiState.value.email
        if (email.isBlank() || _uiState.value.resendCooldown > 0) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingOtp = true, otpError = null, errorMessage = null) }

            val result = ApiRegister.kirimOtp(email)

            result.onSuccess { message ->
                _uiState.update { it.copy(isSendingOtp = false, infoMessage = message.ifBlank { null }) }
                startCooldownTimer()
            }.onFailure { exception ->
                applyApiError(exception, R.string.error_resend_otp_failed)
            }
        }
    }

    /**
     * Memulai hitung mundur cooldown kirim ulang OTP selama 60 detik per detik di coroutine.
     */
    private fun startCooldownTimer() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            _uiState.update { it.copy(resendCooldown = OTP_RESEND_COOLDOWN_SECONDS) }
            while (_uiState.value.resendCooldown > 0) {
                delay(1000)
                _uiState.update { it.copy(resendCooldown = (it.resendCooldown - 1).coerceAtLeast(0)) }
            }
        }
    }

    /**
     * Memvalidasi panjang OTP minimal 6 digit lalu mendaftarkan akun melalui `ApiRegister.register`;
     * menyimpan sesi saat sukses dan mengirim event navigasi ke onboarding atau beranda.
     */
    fun submitRegisterWithOtp(context: Context) {
        val state = _uiState.value
        if (state.otp.trim().length < 6) {
            _uiState.update { it.copy(otpError = AppStrings.get(R.string.error_otp_length)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, otpError = null, errorMessage = null) }

            val displayName = state.username.trim()
            val result = ApiRegister.register(
                nama = displayName,
                username = displayName,
                email = state.email.trim(),
                kataSandi = state.password,
                otp = state.otp.trim()
            )

            result.onSuccess { authData ->
                simpanSesi(context, authData)
                _uiState.update { it.copy(isLoading = false) }
                _events.send(
                    if (authData.pengguna?.onboardingSelesai == true) {
                        RegisterEvent.NavigateToHome
                    } else {
                        RegisterEvent.NavigateToOnboarding
                    },
                )
            }.onFailure { exception ->
                applyApiError(
                    exception = exception,
                    fallbackRes = R.string.error_register_failed,
                    closeOtpDialogOnFieldError = true,
                )
            }
        }
    }

    /**
     * Mendaftarkan akun menggunakan Google ID token melalui `ApiRegister.registerGoogle`,
     * menyimpan sesi saat sukses, atau menampilkan opsi masuk bila akun sudah terdaftar.
     */
    fun daftarDenganGoogle(context: Context) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    emailError = null,
                    usernameError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    errorMessage = null,
                    infoMessage = null,
                    showSignInAction = false,
                )
            }

            val googleResult = GoogleAuthHelper.getGoogleIdToken(context)
            val idToken = googleResult.getOrElse { exception ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.message?.takeIf { m -> m.isNotBlank() }
                            ?: AppStrings.get(R.string.error_google_signin_cancelled),
                    )
                }
                return@launch
            }

            ApiRegister.registerGoogle(idToken = idToken).onSuccess { authData ->
                simpanSesi(context, authData)
                _uiState.update { it.copy(isLoading = false) }
                _events.send(
                    if (authData.pengguna?.onboardingSelesai == true) {
                        RegisterEvent.NavigateToHome
                    } else {
                        RegisterEvent.NavigateToOnboarding
                    },
                )
            }.onFailure { exception ->
                val apiEx = exception as? ApiValidationException
                val isAlreadyRegistered = apiEx?.httpCode == 409 ||
                    exception.message.orEmpty().contains("sudah terdaftar", ignoreCase = true) ||
                    exception.message.orEmpty().contains("already registered", ignoreCase = true)
                val msg = exception.message?.takeIf { it.isNotBlank() }
                    ?: AppStrings.get(
                        if (isAlreadyRegistered) R.string.error_google_already_registered
                        else R.string.error_google_register_failed,
                    )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg,
                        showSignInAction = isAlreadyRegistered,
                    )
                }
            }
        }
    }

    /**
     * Menyimpan sesi autentikasi ke `SessionManager` dan menyinkronkan token FCM jika aktif.
     */
    private fun simpanSesi(context: Context, authData: AuthData) {
        val sesi = SessionManager.getInstance(context)
        sesi.saveAuthSession(authData)
        FcmTokenManager.syncIfLoggedIn(context)
    }

    private companion object {
        const val OTP_RESEND_COOLDOWN_SECONDS = 60
    }
}
