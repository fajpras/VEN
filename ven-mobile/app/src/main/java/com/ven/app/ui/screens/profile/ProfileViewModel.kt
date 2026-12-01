package com.ven.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiPameran
import com.ven.app.data.api.ApiProfil
import com.ven.app.ui.components.feature.MediaGridItem
import com.ven.app.ui.screens.explore.PostsFeedItem
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI

class ProfileViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()

    fun muat() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = it.profile == null,
                    isRefreshing = it.profile != null,
                    errorMessage = null,
                )
            }

            val profil = ApiProfil.profil()
            if (profil.isFailure) {
                tampilkanGagal(profil.exceptionOrNull()?.message ?: "Gagal memuat profil")
                return@launch
            }

            val minat = ApiProfil.minat()
            if (minat.isFailure) {
                tampilkanGagal(minat.exceptionOrNull()?.message ?: "Gagal memuat minat")
                return@launch
            }

            val pengguna = profil.getOrThrow()
            val normalizedAvatarUrl = pengguna.fotoProfil
                ?.takeIf { it.isNotBlank() }
                ?.let { normalisasiUrl(it) }

            val profile = Profile(
                username = pengguna.namaPanggilan.orEmpty(),
                fullName = pengguna.nama.orEmpty(),
                postCount = ApiProfil.jumlahKarya().getOrDefault(0),
                exhibitCount = ApiProfil.jumlahPameran().getOrDefault(0),
                skills = minat.getOrThrow().map { Skill(it.nama) },
                bio = pengguna.deskripsi.orEmpty(),
                email = pengguna.email.orEmpty(),
                phone = pengguna.nomorHp.orEmpty(),
                avatarUrl = normalizedAvatarUrl,
            )

            val rawKarya = ApiProfil.listKaryaMilikku().getOrDefault(emptyList())
            val rawPameran = ApiProfil.listPameranMilikku().getOrDefault(emptyList())

            val posts = rawKarya.map { k ->
                MediaGridItem(
                    id = k.idKarya,
                    title = k.judul,
                    imageUrl = k.fileUrl ?: k.file,
                )
            }
            val exhibits = rawPameran.map { p ->
                MediaGridItem(
                    id = p.idPameran.toString(),
                    title = p.judul,
                    imageUrl = p.banner,
                )
            }
            val authorName = pengguna.namaPanggilan.orEmpty().ifBlank { pengguna.nama.orEmpty() }
            val feedPosts = rawKarya.map { k ->
                val videoPost = k.jenis.equals("video", ignoreCase = true)
                PostsFeedItem(
                    id = k.idKarya,
                    username = if (authorName.startsWith("@")) authorName else "@$authorName",
                    userId = pengguna.idPengguna,
                    userAvatarUrl = normalizedAvatarUrl,
                    title = k.judul,
                    timestampText = DateFormatter.formatRelativeTime(k.createdAt),
                    description = k.deskripsi ?: "",
                    imageUrl = k.fileUrl ?: k.file,
                    isVideo = videoPost,
                    pameranId = k.idPameran?.toString(),
                    aspectRatio = if (videoPost) 16f / 9f else 4f / 5f,
                )
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    profile = profile,
                    posts = posts,
                    exhibits = exhibits,
                    feedPosts = feedPosts,
                    errorMessage = null,
                )
            }
        }
    }

    fun pilihTab(tab: ProfileTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun aturSkillSheet(buka: Boolean) {
        _uiState.update { it.copy(isSkillSheetOpen = buka) }
    }

    fun hapusPameran(exhibitId: String) {
        viewModelScope.launch {
            ApiPameran.deletePameran(exhibitId).onSuccess {
                muat()
            }
        }
    }

    private fun tampilkanGagal(pesan: String) {
        _uiState.update {
            if (it.profile != null) {
                it.copy(isLoading = false, isRefreshing = false, errorMessage = null)
            } else {
                it.copy(isLoading = false, isRefreshing = false, errorMessage = pesan)
            }
        }
    }

    companion object {
        // Photo URLs saved via local dev requests may contain 127.0.0.1/localhost;
        // rewrite the host to the active API base URL so devices/emulators can reach it.
        internal fun normalisasiUrl(url: String, baseUrl: String = ApiClient.getBaseUrl()): String {
            val asal = runCatching { URI(url) }.getOrNull() ?: return url
            if (asal.host != "127.0.0.1" && asal.host != "localhost") return url

            val dasar = runCatching { URI(baseUrl) }.getOrNull() ?: return url
            val host = dasar.host ?: return url

            return runCatching {
                URI(
                    asal.scheme ?: dasar.scheme,
                    null,
                    host,
                    if (dasar.port > 0) dasar.port else -1,
                    asal.path,
                    asal.query,
                    asal.fragment,
                ).toString()
            }.getOrDefault(url)
        }
    }
}
