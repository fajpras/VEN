package com.ven.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiHome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val apiHome: ApiHome = ApiClient.createService(ApiHome::class.java),
    autoLoad: Boolean = true,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(isLoading = autoLoad))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var activeUserId: String? = null
    private var feedJob: Job? = null

    init {
        if (autoLoad) {
            muatDataBeranda()
        }
    }

    /**
     * Menyiapkan sesi feed beranda untuk `userId`; mereset state dan memuat ulang bila pengguna
     * berganti, atau memuat data jika daftar postingan masih kosong.
     */
    fun onSessionReady(userId: String) {
        if (userId.isBlank()) return
        if (activeUserId != userId) {
            activeUserId = userId
            feedJob?.cancel()
            _uiState.value = HomeUiState(isLoading = true)
            muatDataBeranda(isRefresh = false, filterSeen = false)
        } else if (_uiState.value.posts.isEmpty() && !_uiState.value.isLoading) {
            muatDataBeranda(isRefresh = false, filterSeen = false)
        }
    }

    /**
     * Menghapus ID pengguna aktif, membatalkan job feed yang berjalan, dan mengosongkan state beranda.
     */
    fun resetSession() {
        activeUserId = null
        feedJob?.cancel()
        _uiState.value = HomeUiState(isLoading = false)
    }

    /**
     * Menyegarkan feed beranda dengan menandai `isLoading` (saat kosong) atau `isRefreshing`
     * (saat sudah ada data), lalu memanggil `muatDataBeranda`.
     */
    fun muatUlang(filterSeen: Boolean = true) {
        _uiState.update {
            it.copy(
                isLoading = it.posts.isEmpty(),
                isRefreshing = it.posts.isNotEmpty(),
                errorMessage = null,
            )
        }
        muatDataBeranda(isRefresh = true, filterSeen = filterSeen)
    }

    /**
     * Mengambil rekomendasi karya dari `apiHome.getRekomendasiKarya` dengan filter `seenPostIds`
     * (maks. 30 ID), menelusuri halaman lanjutan jika perlu, serta mempertahankan postingan lama
     * (stale-while-revalidate) bila hasil refresh gagal atau kosong.
     */
    private fun muatDataBeranda(isRefresh: Boolean = false, filterSeen: Boolean = false) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentSeen = if (filterSeen) {
                    _uiState.value.seenPostIds + _uiState.value.posts.map { it.id }.toSet()
                } else {
                    _uiState.value.seenPostIds
                }

                val excludeParam = if (filterSeen && currentSeen.isNotEmpty()) {
                    currentSeen.take(30).joinToString(",")
                } else null

                val karyaRes = apiHome.getRekomendasiKarya(
                    page = 1,
                    exclude = excludeParam,
                    refresh = if (isRefresh) true else null,
                )

                val paginatedKarya = karyaRes.body()?.data
                val rawPosts = if (karyaRes.isSuccessful) {
                    paginatedKarya?.data?.map { it.toPostItem() } ?: emptyList()
                } else {
                    emptyList()
                }

                var currentPage = 1
                var lastPage = paginatedKarya?.lastPage ?: 1
                var filteredPosts = if (filterSeen && currentSeen.isNotEmpty()) {
                    rawPosts.filterNot { it.id in currentSeen }
                } else {
                    rawPosts
                }

                while (filteredPosts.isEmpty() && currentPage < lastPage) {
                    currentPage++
                    val nextPageRes = apiHome.getRekomendasiKarya(
                        page = currentPage,
                        exclude = excludeParam,
                        refresh = if (isRefresh) true else null,
                    )
                    if (nextPageRes.isSuccessful) {
                        val nextData = nextPageRes.body()?.data
                        val nextBatch = nextData?.data?.map { it.toPostItem() } ?: emptyList()
                        lastPage = nextData?.lastPage ?: lastPage
                        val fresh = if (filterSeen && currentSeen.isNotEmpty()) {
                            nextBatch.filterNot { it.id in currentSeen }
                        } else {
                            nextBatch
                        }
                        filteredPosts = fresh
                    } else {
                        break
                    }
                }

                var finalPosts = when {
                    filteredPosts.isNotEmpty() -> filteredPosts
                    rawPosts.isNotEmpty() -> {
                        val currentFirstId = _uiState.value.posts.firstOrNull()?.id
                        val shuffled = rawPosts.shuffled()
                        if (shuffled.firstOrNull()?.id == currentFirstId && shuffled.size > 1) {
                            shuffled.drop(1) + shuffled.take(1)
                        } else {
                            shuffled
                        }
                    }
                    else -> emptyList()
                }

                if (finalPosts.isEmpty() && filterSeen) {
                    val fallbackRes = apiHome.getRekomendasiKarya(page = 1, refresh = true)
                    if (fallbackRes.isSuccessful) {
                        val fallbackBatch = fallbackRes.body()?.data?.data?.map { it.toPostItem() } ?: emptyList()
                        if (fallbackBatch.isNotEmpty()) {
                            finalPosts = fallbackBatch.shuffled()
                        }
                    }
                }

                // Stale-while-revalidate: pertahankan postingan sebelumnya saat refresh gagal/kosong
                val safePosts = (if (finalPosts.isNotEmpty()) finalPosts else _uiState.value.posts)
                    .distinctBy { it.id }

                val updatedSeen = if (filteredPosts.isNotEmpty()) {
                    currentSeen + safePosts.map { it.id }.toSet()
                } else {
                    safePosts.map { it.id }.toSet()
                }
                val canMore = safePosts.isNotEmpty()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        canLoadMore = canMore,
                        currentPage = currentPage,
                        posts = safePosts,
                        seenPostIds = updatedSeen,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = if (it.posts.isEmpty()) {
                            e.localizedMessage ?: "Gagal memuat feed beranda."
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    /**
     * Memuat halaman postingan berikutnya dengan `exclude` hingga 100 ID terakhir serta fallback
     * halaman 1/`refresh = true`, lalu menambahkan item unik ke daftar feed.
     */
    fun loadNextChunk() {
        val currentState = _uiState.value
        if (currentState.isLoading || currentState.isLoadingMore || !currentState.canLoadMore) {
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingMore = true) }
            val nextPage = currentState.currentPage + 1
            val currentSeen = currentState.seenPostIds + currentState.posts.map { it.id }.toSet()
            val excludeParam = if (currentSeen.isNotEmpty()) currentSeen.toList().takeLast(100).joinToString(",") else null

            try {
                val res = apiHome.getRekomendasiKarya(page = nextPage, exclude = excludeParam)
                val paginated = res.body()?.data
                var newPosts = if (res.isSuccessful) paginated?.data?.map { it.toPostItem() } ?: emptyList() else emptyList()

                if (newPosts.isEmpty()) {
                    val fallbackRes = apiHome.getRekomendasiKarya(page = 1, exclude = excludeParam)
                    if (fallbackRes.isSuccessful) {
                        val fbBatch = fallbackRes.body()?.data?.data?.map { it.toPostItem() } ?: emptyList()
                        if (fbBatch.isNotEmpty()) {
                            newPosts = fbBatch
                        }
                    }
                }

                if (newPosts.isEmpty()) {
                    val freshRes = apiHome.getRekomendasiKarya(page = 1, refresh = true)
                    if (freshRes.isSuccessful) {
                        val freshBatch = freshRes.body()?.data?.data?.map { it.toPostItem() } ?: emptyList()
                        if (freshBatch.isNotEmpty()) {
                            newPosts = freshBatch.shuffled()
                        }
                    }
                }

                if (newPosts.isNotEmpty()) {
                    val filteredFresh = newPosts.filterNot { it.id in currentSeen }
                    val toAppend = if (filteredFresh.isNotEmpty()) filteredFresh else newPosts
                    _uiState.update {
                        val merged = (it.posts + toAppend).distinctBy { item -> item.id }
                        val updatedSeen = it.seenPostIds + toAppend.map { post -> post.id }.toSet()
                        val hasNewUniqueItems = merged.size > it.posts.size
                        it.copy(
                            isLoadingMore = false,
                            canLoadMore = hasNewUniqueItems,
                            currentPage = nextPage,
                            posts = merged,
                            seenPostIds = updatedSeen,
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoadingMore = false, canLoadMore = false) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}
