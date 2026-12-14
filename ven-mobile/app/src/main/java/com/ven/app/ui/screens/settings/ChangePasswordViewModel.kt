package com.ven.app.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiProfil
import com.ven.app.data.api.ApiValidationException
import com.ven.app.ui.screens.auth.PasswordValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ChangePasswordUiState(
    val kataSandiSaatIni: String = "",
    val kataSandi: String = "",
    val konfirmasiKataSandi: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val currentPasswordError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val isSuccess: Boolean = false,
) {
    val isPasswordStrong: Boolean get() = PasswordValidator.isStrong(kataSandi)

    val isSameAsCurrent: Boolean
        get() = kataSandiSaatIni.isNotEmpty() && kataSandi.isNotEmpty() && kataSandi == kataSandiSaatIni

    val isPasswordMatch: Boolean get() = kataSandi == konfirmasiKataSandi

    val isFormValid: Boolean
        get() = kataSandiSaatIni.isNotBlank() &&
                isPasswordStrong &&
                !isSameAsCurrent &&
                konfirmasiKataSandi.isNotEmpty() &&
                isPasswordMatch &&
                !isLoading
}

/**
 * Mengganti kata sandi pengguna melalui endpoint PUT /api/profil/kata-sandi.
 */
class ChangePasswordViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ChangePasswordUiState())
    val uiState = _uiState.asStateFlow()

    fun onKataSandiSaatIniChange(value: String) =
        _uiState.update { it.copy(kataSandiSaatIni = value, currentPasswordError = null, errorMessage = null) }

    fun onKataSandiChange(value: String) =
        _uiState.update { it.copy(kataSandi = value, newPasswordError = null, confirmPasswordError = null, errorMessage = null) }

    fun onKonfirmasiChange(value: String) =
        _uiState.update { it.copy(konfirmasiKataSandi = value, confirmPasswordError = null, errorMessage = null) }

    /**
     * Memvalidasi kata sandi saat ini, kekuatan dan keunikan kata sandi baru, serta konfirmasinya
     * sebelum memanggil `ApiProfil.updateKataSandi` dan memetakan error field dari server.
     */
    fun simpan() {
        val state = _uiState.value
        if (state.kataSandiSaatIni.isBlank()) {
            _uiState.update {
                it.copy(currentPasswordError = AppStrings.get(R.string.error_current_password_required), errorMessage = null)
            }
            return
        }
        if (!state.isPasswordStrong) {
            _uiState.update {
                it.copy(newPasswordError = AppStrings.get(R.string.error_password_weak), errorMessage = null)
            }
            return
        }
        if (state.isSameAsCurrent) {
            _uiState.update {
                it.copy(newPasswordError = AppStrings.get(R.string.settings_change_password_same_as_current), errorMessage = null)
            }
            return
        }
        if (!state.isPasswordMatch) {
            _uiState.update {
                it.copy(confirmPasswordError = AppStrings.get(R.string.register_error_confirm), errorMessage = null)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    currentPasswordError = null,
                    newPasswordError = null,
                    confirmPasswordError = null,
                )
            }

            val result = ApiProfil.updateKataSandi(
                kataSandiSaatIni = state.kataSandiSaatIni,
                kataSandi = state.kataSandi,
            )

            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSuccess = true) }
            }.onFailure { exception ->
                val apiEx = exception as? ApiValidationException
                val curErr = apiEx?.fieldError("kata_sandi_saat_ini", "kata_sandi_lama", "current_password")
                val newErr = apiEx?.fieldError("kata_sandi", "kata_sandi_baru", "password")
                val hasFieldErr = curErr != null || newErr != null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentPasswordError = curErr,
                        newPasswordError = newErr,
                        errorMessage = if (hasFieldErr) null else (exception.message ?: AppStrings.get(R.string.error_change_password_failed)),
                    )
                }
            }
        }
    }
}
