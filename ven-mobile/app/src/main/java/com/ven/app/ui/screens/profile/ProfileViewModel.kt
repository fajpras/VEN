package com.ven.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiPameran
import com.ven.app.data.api.ApiProfil
import com.ven.app.data.api.models.KaryaItemModel
import com.ven.app.data.api.models.KategoriModel
import com.ven.app.data.api.models.PameranItemModel
import com.ven.app.data.api.models.UserModel
import com.ven.app.ui.components.feature.MediaGridItem
import com.ven.app.ui.screens.explore.PostsFeedItem
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.net.URI

interface ProfileDataSource {
    suspend fun profil(): Result<UserModel>
    suspend fun minat(): Result<List<KategoriModel>>
    suspend fun jumlahKarya(): Result<Int>
    suspend fun jumlahPameran(): Result<Int>
    suspend fun listKaryaMilikku(): Result<List<KaryaItemModel>>
    suspend fun listPameranMilikku(): Result<List<PameranItemModel>>
    suspend fun deletePameran(exhibitId: String): Result<Unit>
}

object ApiProfileDataSource : ProfileDataSource {
    override suspend fun profil() = ApiProfil.profil()
    override suspend fun minat() = ApiProfil.minat()
    override suspend fun jumlahKarya() = ApiProfil.jumlahKarya()
    override suspend fun jumlahPameran() = ApiProfil.jumlahPameran()
    override suspend fun listKaryaMilikku() = ApiProfil.listKaryaMilikku()
    override suspend fun listPameranMilikku() = ApiProfil.listPameranMilikku()
    override suspend fun deletePameran(exhibitId: String) = ApiPameran.deletePameran(exhibitId)
}

class ProfileViewModel(
    private val dataSource: ProfileDataSource = ApiProfileDataSource,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()

    private var activeUserId: String? = null
    private var loadJob: Job? = null

    /**
     * Menginisialisasi profil untuk `userId`; mereset state dan memuat ulang seluruh data bila
     * pengguna berganti, atau memuat ulang ketika `profile` saat ini masih `null`.
     */
    fun onSessionReady(userId: String) {
        if (userId.isBlank()) return
        if (activeUserId != userId) {
            activeUserId = userId
            loadJob?.cancel()
            _uiState.value = ProfileUiState(isLoading = true)
            muat()
        } else if (_uiState.value.profile == null) {
            muat()
        }
    }

    /**
     * Menghapus ID pengguna aktif, membatalkan job pemuatan yang berjalan, dan mereset state profil.
     */
    fun resetSession() {
        activeUserId = null
        loadJob?.cancel()
        _uiState.value = ProfileUiState(isLoading = true)
    }

    /**
     * Mengambil data profil, minat, statistik, karya, dan pameran secara paralel dalam
     * `supervisorScope`, menormalisasi URL avatar lokal, lalu memperbarui state UI.
     */
    fun muat() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcher) {
            _uiState.update {
                it.copy(
                    isLoading = it.profile == null,
                    isRefreshing = it.profile != null,
                    errorMessage = null,
                )
            }

            try {
                supervisorScope {
                    val profilDeferred = async { dataSource.profil() }
                    val minatDeferred = async { dataSource.minat() }
                    val jumlahKaryaDeferred = async { dataSource.jumlahKarya() }
                    val jumlahPameranDeferred = async { dataSource.jumlahPameran() }
                    val listKaryaDeferred = async { dataSource.listKaryaMilikku() }
                    val listPameranDeferred = async { dataSource.listPameranMilikku() }

                    val profil = profilDeferred.await()
                    if (profil.isFailure) {
                        tampilkanGagal(profil.exceptionOrNull()?.message ?: "Gagal memuat profil")
                        return@supervisorScope
                    }

                    val pengguna = profil.getOrThrow()
                    val minat = minatDeferred.await().getOrDefault(emptyList())
                    val jumlahKarya = jumlahKaryaDeferred.await()
                    val jumlahPameran = jumlahPameranDeferred.await()
                    val rawKarya = listKaryaDeferred.await().getOrDefault(emptyList())
                    val rawPameran = listPameranDeferred.await().getOrDefault(emptyList())

                    val normalizedAvatarUrl = pengguna.fotoProfil
                        ?.takeIf { it.isNotBlank() }
                        ?.let { normalisasiUrl(it) }

                    val profile = Profile(
                        username = pengguna.namaPanggilan.orEmpty(),
                        fullName = pengguna.nama.orEmpty(),
                        postCount = jumlahKarya.getOrDefault(rawKarya.size),
                        exhibitCount = jumlahPameran.getOrDefault(rawPameran.size),
                        skills = minat.map { Skill(it.nama) },
                        bio = pengguna.deskripsi.orEmpty(),
                        email = pengguna.email.orEmpty(),
                        avatarUrl = normalizedAvatarUrl,
                    )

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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                tampilkanGagal(e.localizedMessage ?: "Gagal memuat profil")
            }
        }
    }

    /**
     * Menyegarkan daftar karya, pameran, dan jumlahnya secara paralel tanpa menimpa data profil
     * yang sudah tampil jika gagal; memanggil `muat()` penuh bila profil belum dimuat.
     */
    fun refreshPostsAndExhibits() {
        val currentProfile = _uiState.value.profile
        if (currentProfile == null) {
            muat()
            return
        }
        viewModelScope.launch(dispatcher) {
            try {
                supervisorScope {
                    val jumlahKaryaDeferred = async { dataSource.jumlahKarya() }
                    val jumlahPameranDeferred = async { dataSource.jumlahPameran() }
                    val listKaryaDeferred = async { dataSource.listKaryaMilikku() }
                    val listPameranDeferred = async { dataSource.listPameranMilikku() }

                    val rawKarya = listKaryaDeferred.await().getOrNull()
                    val rawPameran = listPameranDeferred.await().getOrNull()
                    val postCount = jumlahKaryaDeferred.await().getOrNull()
                        ?: rawKarya?.size
                        ?: currentProfile.postCount
                    val exhibitCount = jumlahPameranDeferred.await().getOrNull()
                        ?: rawPameran?.size
                        ?: currentProfile.exhibitCount

                    val authorName = currentProfile.username.ifBlank { currentProfile.fullName }

                    _uiState.update { state ->
                        val updatedPosts = rawKarya?.map { k ->
                            MediaGridItem(
                                id = k.idKarya,
                                title = k.judul,
                                imageUrl = k.fileUrl ?: k.file,
                            )
                        } ?: state.posts
                        val updatedExhibits = rawPameran?.map { p ->
                            MediaGridItem(
                                id = p.idPameran.toString(),
                                title = p.judul,
                                imageUrl = p.banner,
                            )
                        } ?: state.exhibits
                        val updatedFeedPosts = rawKarya?.map { k ->
                            val videoPost = k.jenis.equals("video", ignoreCase = true)
                            PostsFeedItem(
                                id = k.idKarya,
                                username = if (authorName.startsWith("@")) authorName else "@$authorName",
                                userId = activeUserId,
                                userAvatarUrl = currentProfile.avatarUrl,
                                title = k.judul,
                                timestampText = DateFormatter.formatRelativeTime(k.createdAt),
                                description = k.deskripsi ?: "",
                                imageUrl = k.fileUrl ?: k.file,
                                isVideo = videoPost,
                                pameranId = k.idPameran?.toString(),
                                aspectRatio = if (videoPost) 16f / 9f else 4f / 5f,
                            )
                        } ?: state.feedPosts

                        state.copy(
                            profile = (state.profile ?: currentProfile).copy(
                                postCount = postCount,
                                exhibitCount = exhibitCount,
                            ),
                            posts = updatedPosts,
                            exhibits = updatedExhibits,
                            feedPosts = updatedFeedPosts,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Jangan timpa konten profil yang sudah dimuat bila refresh ringan gagal
            }
        }
    }

    fun pilihTab(tab: ProfileTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun aturSkillSheet(buka: Boolean) {
        _uiState.update { it.copy(isSkillSheetOpen = buka) }
    }

    /**
     * Menghapus pameran berdasarkan `exhibitId` dan menyegarkan daftar karya serta pameran saat sukses.
     */
    fun hapusPameran(exhibitId: String) {
        viewModelScope.launch(dispatcher) {
            dataSource.deletePameran(exhibitId).onSuccess {
                refreshPostsAndExhibits()
            }
        }
    }

    /**
     * Menghentikan indikator loading/refresh dan hanya menetapkan `errorMessage` jika data
     * profil belum tersedia di state.
     */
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
        /**
         * Menulis ulang host `127.0.0.1` atau `localhost` pada URL menjadi host dan port dari
         * `baseUrl` API aktif agar gambar dapat dimuat pada perangkat fisik maupun emulator.
         */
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
