package com.ven.app.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiProfil
import com.ven.app.data.api.ApiValidationException
import com.ven.app.data.api.models.KategoriModel
import com.ven.app.data.api.models.UserModel
import com.ven.app.util.isSessionExpired
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

@Immutable
data class ProfileSettingsUiState(
    val categories: List<KategoriModel> = emptyList(),
    val selectedIds: Set<Int> = emptySet(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val fotoProfilUrl: String? = null,
    val pengguna: UserModel? = null,
    val errorMessage: String? = null,
    val usernameError: String? = null,
    val nameError: String? = null,
    val descriptionError: String? = null,
    val isSaved: Boolean = false,
    val isSessionExpired: Boolean = false,
)

/**
 * Memuat kategori minat terbaru dan menyimpan perubahan profil + minat.
 */
class ProfileSettingsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileSettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        muat()
    }

    /**
     * Mengambil daftar seluruh kategori dan minat pengguna dari `ApiProfil` secara berurutan,
     * serta menandai `isSessionExpired` bila permintaan gagal akibat sesi berakhir.
     */
    fun muat() {
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val kategori = ApiProfil.kategori()
            if (kategori.isFailure) {
                val pesan = kategori.exceptionOrNull()?.message
                    ?: AppStrings.get(R.string.error_load_interests_failed)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = pesan,
                        isSessionExpired = pesan.isSessionExpired(),
                    )
                }
                return@launch
            }

            val minat = ApiProfil.minat()
            if (minat.isFailure) {
                val pesan = minat.exceptionOrNull()?.message
                    ?: AppStrings.get(R.string.error_load_interests_failed)
                _uiState.update {
                    it.copy(
                        categories = emptyList(),
                        selectedIds = emptySet(),
                        isLoading = false,
                        errorMessage = pesan,
                        isSessionExpired = pesan.isSessionExpired(),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    categories = kategori.getOrElse { emptyList() },
                    selectedIds = minat.getOrElse { emptyList() }
                        .map { item -> item.idKategori }
                        .toSet(),
                    isLoading = false,
                    errorMessage = null,
                )
            }
        }
    }

    /**
     * Menyimpan perubahan profil ke `ApiProfil.updateProfil` lalu menyinkronkan minat jika kategori
     * tersedia; memetakan error validasi field serta mendeteksi sesi berakhir.
     */
    fun simpan(data: ProfileSettingsData) {
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    usernameError = null,
                    nameError = null,
                    descriptionError = null,
                    isSaved = false,
                )
            }

            val profil = ApiProfil.updateProfil(
                nama = data.name.trim(),
                namaPanggilan = data.username.trim(),
                deskripsi = data.description.trim(),
            )

            if (profil.isFailure) {
                val exception = profil.exceptionOrNull()
                val apiEx = exception as? ApiValidationException
                val userErr = apiEx?.fieldError("nama_panggilan", "username")
                val nameErr = apiEx?.fieldError("nama", "name")
                val descErr = apiEx?.fieldError("deskripsi", "description")
                val hasFieldErr = userErr != null || nameErr != null || descErr != null
                val pesan = exception?.message ?: AppStrings.get(R.string.error_save_profile_failed)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        usernameError = userErr,
                        nameError = nameErr,
                        descriptionError = descErr,
                        errorMessage = if (hasFieldErr) null else pesan,
                        isSessionExpired = pesan.isSessionExpired(),
                    )
                }
                return@launch
            }

            val pengguna = profil.getOrThrow()
            _uiState.update { it.copy(pengguna = pengguna) }

            if (_uiState.value.categories.isNotEmpty()) {
                val minat = ApiProfil.simpanMinat(data.interestIds)
                if (minat.isFailure) {
                    val pesan = minat.exceptionOrNull()?.message
                        ?: AppStrings.get(R.string.error_generic_unexpected)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = pesan,
                            isSessionExpired = pesan.isSessionExpired(),
                        )
                    }
                    return@launch
                }
            }

            _uiState.update {
                it.copy(isSaving = false, isSaved = true, pengguna = pengguna)
            }
        }
    }

    fun clearFieldErrors() {
        _uiState.update {
            it.copy(
                usernameError = null,
                nameError = null,
                descriptionError = null,
                errorMessage = null,
            )
        }
    }

    fun tampilkanGagal(pesan: String) {
        _uiState.update { it.copy(errorMessage = pesan) }
    }

    /**
     * Mengunggah file foto profil baru ke `ApiProfil.uploadFoto` secara idempoten terhadap status
     * `isUploadingPhoto`, lalu memperbarui `fotoProfilUrl` dan data `pengguna` saat berhasil.
     */
    fun uploadFoto(file: File, mimeType: String) {
        if (_uiState.value.isUploadingPhoto) return

        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true, errorMessage = null) }

            val result = ApiProfil.uploadFoto(file, mimeType)

            result.onSuccess { pengguna ->
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        fotoProfilUrl = pengguna.fotoProfil,
                        pengguna = pengguna,
                        errorMessage = null,
                    )
                }
            }.onFailure { exception ->
                val pesan = exception.message ?: AppStrings.get(R.string.error_generic_unexpected)
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        errorMessage = pesan,
                        isSessionExpired = pesan.isSessionExpired(),
                    )
                }
            }
        }
    }
}
