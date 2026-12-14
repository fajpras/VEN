package com.ven.app.ui.screens.auth

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.AccountSuspendedException
import com.ven.app.data.api.AccountSuspensionInfo
import com.ven.app.data.api.ApiLogin
import com.ven.app.data.api.ApiValidationException
import com.ven.app.data.api.SessionManager
import com.ven.app.util.FcmTokenManager
import com.ven.app.util.GoogleAuthHelper
import kotlinx.coroutines.launch

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val showRegisterAction: Boolean = false,
    val suspensionInfo: AccountSuspensionInfo? = null,
)

class LoginViewModel : ViewModel() {
    var state by mutableStateOf(LoginUiState())
        private set

    fun onIdentifierChange(value: String) {
        state = state.copy(identifier = value, identifierError = null, errorMessage = null, showRegisterAction = false)
    }

    /**
     * Mengisi field identifier dari nilai bawaan hanya jika nilai tidak kosong
     * dan input identifier saat ini masih kosong.
     */
    fun prefillIdentifierIfEmpty(value: String?) {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isNotBlank() && state.identifier.isBlank()) {
            state = state.copy(identifier = trimmed, identifierError = null, errorMessage = null, showRegisterAction = false)
        }
    }

    fun onPasswordChange(value: String) {
        state = state.copy(password = value, passwordError = null, errorMessage = null, showRegisterAction = false)
    }

    fun dismissSuspension() {
        state = state.copy(suspensionInfo = null)
    }

    /**
     * Memvalidasi kredensial dan memanggil `ApiLogin.login`, menyimpan sesi serta token FCM
     * saat sukses, atau memetakan status akun ditangguhkan dan error validasi field ke UI.
     */
    fun login(context: Context, onSuccess: (needsOnboarding: Boolean) -> Unit) {
        val identifier = state.identifier.trim()
        val password = state.password

        val idErr = if (identifier.isBlank()) AppStrings.get(R.string.error_identifier_required) else null
        val pwErr = if (password.isBlank()) AppStrings.get(R.string.error_password_required) else null
        if (idErr != null || pwErr != null) {
            state = state.copy(
                identifierError = idErr,
                passwordError = pwErr,
                errorMessage = null,
            )
            return
        }

        viewModelScope.launch {
            state = state.copy(
                isLoading = true,
                identifierError = null,
                passwordError = null,
                errorMessage = null,
            )

            val result = ApiLogin.login(identitas = identifier, kataSandi = password)

            result.onSuccess { authData ->
                val sessionManager = SessionManager.getInstance(context)
                sessionManager.saveAuthSession(authData)
                FcmTokenManager.syncIfLoggedIn(context)

                state = state.copy(isLoading = false)
                onSuccess(authData.pengguna?.needsOnboarding == true)
            }.onFailure { exception ->
                if (exception is AccountSuspendedException) {
                    state = state.copy(
                        isLoading = false,
                        errorMessage = null,
                        suspensionInfo = exception.info,
                    )
                } else {
                    val apiEx = exception as? ApiValidationException
                    val fieldIdErr = apiEx?.fieldError("identitas", "email", "nama_panggilan")
                    val fieldPwErr = apiEx?.fieldError("kata_sandi", "password")
                    val fallback = AppStrings.get(R.string.error_login_failed)
                    val generalErr = if (fieldIdErr != null || fieldPwErr != null) {
                        null
                    } else {
                        exception.message?.takeIf { it.isNotBlank() } ?: fallback
                    }
                    state = state.copy(
                        isLoading = false,
                        identifierError = fieldIdErr,
                        passwordError = fieldPwErr,
                        errorMessage = generalErr,
                    )
                }
            }
        }
    }

    /**
     * Mengambil Google ID token dan menukarkannya melalui `ApiLogin.loginGoogle`, menyimpan
     * sesi saat berhasil, atau menangani akun ditangguhkan dan akun yang belum terdaftar.
     */
    fun loginWithGoogle(context: Context, onSuccess: (needsOnboarding: Boolean) -> Unit) {
        viewModelScope.launch {
            state = state.copy(
                isLoading = true,
                identifierError = null,
                passwordError = null,
                errorMessage = null,
                showRegisterAction = false,
            )

            val googleResult = GoogleAuthHelper.getGoogleIdToken(context)

            googleResult.onSuccess { idToken ->
                val loginResult = ApiLogin.loginGoogle(idToken = idToken)

                loginResult.onSuccess { authData ->
                    val sessionManager = SessionManager.getInstance(context)
                    sessionManager.saveAuthSession(authData)
                    FcmTokenManager.syncIfLoggedIn(context)

                    state = state.copy(isLoading = false)
                    onSuccess(authData.pengguna?.needsOnboarding == true)
                }.onFailure { loginException ->
                    if (loginException is AccountSuspendedException) {
                        state = state.copy(
                            isLoading = false,
                            errorMessage = null,
                            showRegisterAction = false,
                            suspensionInfo = loginException.info,
                        )
                        return@onFailure
                    }
                    val apiEx = loginException as? ApiValidationException
                    val isNotRegistered = apiEx?.httpCode == 404 ||
                        loginException.message.orEmpty().contains("belum terdaftar", ignoreCase = true) ||
                        loginException.message.orEmpty().contains("not registered", ignoreCase = true)
                    val msg = loginException.message?.takeIf { it.isNotBlank() }
                        ?: AppStrings.get(
                            if (isNotRegistered) R.string.error_google_not_registered
                            else R.string.error_google_signin_failed,
                        )
                    state = state.copy(
                        isLoading = false,
                        errorMessage = msg,
                        showRegisterAction = isNotRegistered,
                    )
                }
            }.onFailure { exception ->
                state = state.copy(
                    isLoading = false,
                    errorMessage = exception.message?.takeIf { it.isNotBlank() }
                        ?: AppStrings.get(R.string.error_google_signin_cancelled),
                )
            }
        }
    }
}
