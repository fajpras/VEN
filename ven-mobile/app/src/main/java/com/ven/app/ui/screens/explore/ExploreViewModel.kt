package com.ven.app.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.VenApplication
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiPencarian
import com.ven.app.data.api.ApiProfil
import com.ven.app.data.api.models.KaryaItemModel
import com.ven.app.data.api.models.PameranItemModel
import com.ven.app.data.api.models.UserModel
import com.ven.app.data.preference.ExploreHistoryPreferences
import com.ven.app.data.preference.ExploreHistoryStore
import com.ven.app.ui.components.feature.MediaGridItem
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExploreViewModel(
    private val apiPencarian: ApiPencarian = ApiClient.createService(ApiPencarian::class.java),
    private val historyStore: ExploreHistoryStore = ExploreHistoryPreferences.getInstance(VenApplication.instance),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val loadCategories: suspend () -> List<String> = {
        ApiProfil.kategori().getOrNull().orEmpty().map { it.nama }.filter { it.isNotBlank() }
    },
    autoLoad: Boolean = true,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var discoveryJob: Job? = null
    private var activeUserId: String = "guest"

    init {
        val riwayat = historyStore.load(activeUserId)
            .take(10)
            .map { RecentSearchItem.Query(id = "query:$it", query = it) }

        _uiState.update {
            it.copy(
                recentSearches = riwayat,
                availableCategories = exploreCategories,
                isLoadingDiscovery = autoLoad,
            )
        }

        if (autoLoad) {
            muatKategori()
            muatDiscoveryMedia()
        }
    }

    /**
     * Menginisialisasi sesi Explore untuk `userId`; jika berganti pengguna, job aktif
     * dibatalkan, riwayat pencarian lokal dimuat ulang, dan kategori serta media diambil kembali.
     */
    fun onSessionReady(userId: String) {
        if (userId.isBlank()) return
        if (activeUserId != userId) {
            activeUserId = userId
            searchJob?.cancel()
            discoveryJob?.cancel()
            val riwayat = historyStore.load(userId)
                .take(10)
                .map { RecentSearchItem.Query(id = "query:$it", query = it) }
            _uiState.value = ExploreUiState(
                recentSearches = riwayat,
                availableCategories = exploreCategories,
                isLoadingDiscovery = true,
            )
            muatKategori()
            muatDiscoveryMedia()
        } else if (_uiState.value.discoveryMedia.isEmpty() && !_uiState.value.isLoadingDiscovery) {
            muatKategori()
            muatDiscoveryMedia()
        }
    }

    /**
     * Mereset sesi Explore ke `"guest"`, membatalkan job pencarian/discovery aktif, dan mengosongkan state.
     */
    fun resetSession() {
        activeUserId = "guest"
        searchJob?.cancel()
        discoveryJob?.cancel()
        _uiState.value = ExploreUiState(
            availableCategories = exploreCategories,
            isLoadingDiscovery = true,
        )
    }

    /**
     * Menyegarkan konten Explore: mengulang pencarian aktif bila sedang menampilkan hasil,
     * atau memuat ulang discovery media dengan opsi pengecualian item yang sudah dilihat.
     */
    fun muatUlang(filterSeen: Boolean = true) {
        _uiState.update { it.copy(isRefreshing = true) }

        if (_uiState.value.isShowingResults) {
            val query = _uiState.value.searchQuery
            val tab = _uiState.value.selectedTab
            searchJob?.cancel()
            searchJob = viewModelScope.launch(dispatcher) {
                lakukanPencarian(query, tab)
                _uiState.update { it.copy(isRefreshing = false) }
            }
        } else {
            muatDiscoveryMedia(isRefresh = true, filterSeen = filterSeen)
        }
    }

    /**
     * Memuat media discovery dari `apiPencarian.searchKarya` dengan filter kategori dan `exclude`
     * (maks. 30 ID), menelusuri halaman lanjutan atau mengacak hasil bila semua item sudah dilihat,
     * serta mempertahankan cache saat refresh gagal atau kosong.
     */
    fun muatDiscoveryMedia(isRefresh: Boolean = false, filterSeen: Boolean = false) {
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch(dispatcher) {
            val hasCache = _uiState.value.discoveryMedia.isNotEmpty()
            _uiState.update {
                it.copy(
                    isLoadingDiscovery = !hasCache,
                    isRefreshing = if (isRefresh && hasCache) true else it.isRefreshing,
                    hasDiscoveryError = false,
                )
            }

            val state = _uiState.value
            val kategori = state.selectedCategories.toList().ifEmpty { null }
            val currentSeen = if (filterSeen) {
                state.seenMediaIds + state.discoveryMedia.map { it.id }.toSet()
            } else {
                state.seenMediaIds
            }
            val excludeParam = if (filterSeen && currentSeen.isNotEmpty()) {
                currentSeen.take(30).joinToString(",")
            } else {
                null
            }

            try {
                val karyaRes = apiPencarian.searchKarya(
                    query = null,
                    tipe = "karya",
                    page = 1,
                    exclude = excludeParam,
                    refresh = if (isRefresh) true else null,
                    kategori = kategori,
                )

                var items: List<MediaGridItem>? = null
                var feedList: List<PostsFeedItem>? = null
                var hasMore: Boolean? = null
                var currentPage: Int? = null
                var updatedSeen: Set<String>? = null

                if (karyaRes.isSuccessful) {
                    val paginated = karyaRes.body()?.data
                    val rawKarya = paginated?.data.orEmpty()
                    var page = 1
                    var lastPage = paginated?.lastPage ?: 1

                    var filteredKarya = if (filterSeen && currentSeen.isNotEmpty()) {
                        rawKarya.filterNot { it.idKarya in currentSeen }
                    } else {
                        rawKarya
                    }

                    while (filteredKarya.isEmpty() && page < lastPage) {
                        page++
                        val nextRes = apiPencarian.searchKarya(
                            query = null,
                            tipe = "karya",
                            page = page,
                            exclude = excludeParam,
                            refresh = if (isRefresh) true else null,
                            kategori = kategori,
                        )
                        if (nextRes.isSuccessful) {
                            val nextPaginated = nextRes.body()?.data
                            val nextData = nextPaginated?.data.orEmpty()
                            lastPage = nextPaginated?.lastPage ?: lastPage
                            filteredKarya = if (filterSeen && currentSeen.isNotEmpty()) {
                                nextData.filterNot { it.idKarya in currentSeen }
                            } else {
                                nextData
                            }
                        } else {
                            break
                        }
                    }

                    val finalKarya = when {
                        filteredKarya.isNotEmpty() -> filteredKarya
                        rawKarya.isNotEmpty() -> {
                            val currentFirstId = state.discoveryMedia.firstOrNull()?.id
                            val shuffled = rawKarya.shuffled()
                            if (shuffled.firstOrNull()?.idKarya == currentFirstId && shuffled.size > 1) {
                                shuffled.drop(1) + shuffled.take(1)
                            } else {
                                shuffled
                            }
                        }
                        else -> emptyList()
                    }

                    items = finalKarya.map { it.toMediaGridItem() }
                    feedList = finalKarya.map { it.toFeedItem() }
                    hasMore = page < lastPage && items.isNotEmpty()
                    currentPage = page
                    updatedSeen = if (filteredKarya.isNotEmpty()) {
                        currentSeen + items.map { it.id }.toSet()
                    } else {
                        items.map { it.id }.toSet()
                    }
                }

                _uiState.update {
                    val mergedDiscovery = items?.takeIf { list -> list.isNotEmpty() || !isRefresh }
                        ?: it.discoveryMedia
                    it.copy(
                        discoveryMedia = mergedDiscovery,
                        feedPosts = feedList ?: it.feedPosts,
                        currentPostsPage = currentPage ?: it.currentPostsPage,
                        canLoadMorePosts = hasMore ?: it.canLoadMorePosts,
                        seenMediaIds = updatedSeen ?: it.seenMediaIds,
                        isLoadingDiscovery = false,
                        isRefreshing = false,
                        hasDiscoveryError = !karyaRes.isSuccessful && mergedDiscovery.isEmpty(),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDiscovery = false,
                        isRefreshing = false,
                        hasDiscoveryError = it.discoveryMedia.isEmpty(),
                    )
                }
            }
        }
    }

    /**
     * Mengaktifkan atau menonaktifkan mode pencarian; saat ditutup membersihkan query/hasil dan
     * memuat discovery jika cache kosong, sedangkan saat dibuka memicu pencarian bila query terisi.
     */
    fun setSearchActive(active: Boolean) {
        if (!active) {
            searchJob?.cancel()
            val hasCache = _uiState.value.discoveryMedia.isNotEmpty()
            _uiState.update {
                it.copy(
                    isSearchActive = false,
                    searchQuery = "",
                    isLoading = false,
                    hasSearchError = false,
                    resultAccounts = emptyList(),
                    resultPosts = emptyList(),
                    resultExhibits = emptyList(),
                )
            }
            if (!hasCache && !_uiState.value.isLoadingDiscovery) {
                muatDiscoveryMedia()
            }
            return
        }

        _uiState.update { it.copy(isSearchActive = true) }
        if (_uiState.value.searchQuery.isNotBlank()) {
            val query = _uiState.value.searchQuery
            searchJob?.cancel()
            searchJob = viewModelScope.launch(dispatcher) {
                lakukanPencarian(query, _uiState.value.selectedTab)
            }
        }
    }

    /**
     * Membuka atau menutup sheet filter kategori; saat ditutup memicu pemuatan ulang hasil
     * pencarian aktif atau discovery media sesuai filter terbaru.
     */
    fun setFilterSheetOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isFilterSheetOpen = isOpen) }
        if (!isOpen) {
            val state = _uiState.value
            if (state.isShowingResults) {
                searchJob?.cancel()
                searchJob = viewModelScope.launch(dispatcher) {
                    lakukanPencarian(state.searchQuery, state.selectedTab)
                }
            } else {
                muatDiscoveryMedia()
            }
        }
    }

    fun toggleCategory(category: String) {
        _uiState.update { state ->
            val updated = state.selectedCategories.toMutableSet().apply {
                if (!add(category)) remove(category)
            }
            state.copy(selectedCategories = updated)
        }
    }

    fun resetFilter() {
        _uiState.update { it.copy(selectedCategories = emptySet()) }
    }

    /**
     * Memperbarui query pencarian dengan debounce 350 ms sebelum memanggil `lakukanPencarian`,
     * atau langsung mengosongkan hasil saat query kosong.
     */
    fun onQueryChange(query: String) {
        searchJob?.cancel()

        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    isSearchActive = true,
                    hasSearchError = false,
                    isLoading = false,
                    resultAccounts = emptyList(),
                    resultPosts = emptyList(),
                    resultExhibits = emptyList(),
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                searchQuery = query,
                isSearchActive = true,
                isLoading = true,
                hasSearchError = false,
            )
        }

        searchJob = viewModelScope.launch(dispatcher) {
            delay(350)
            lakukanPencarian(query, _uiState.value.selectedTab)
        }
    }

    /**
     * Menyimpan query non-kosong ke riwayat pencarian dan langsung mengeksekusi pencarian.
     */
    fun onSearchSubmit() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        simpanRiwayat(query)
        searchJob?.cancel()
        searchJob = viewModelScope.launch(dispatcher) {
            lakukanPencarian(query, _uiState.value.selectedTab)
        }
    }

    /**
     * Berpindah tab pencarian dan memicu pencarian baru bila `searchQuery` tidak kosong.
     */
    fun onTabChange(tab: ExploreSearchTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        val query = _uiState.value.searchQuery
        if (query.isBlank()) return

        searchJob?.cancel()
        searchJob = viewModelScope.launch(dispatcher) {
            lakukanPencarian(query, tab)
        }
    }

    /**
     * Mengeksekusi permintaan pencarian ke endpoint sesuai `tab` dengan filter kategori aktif
     * dan memetakan hasilnya ke state UI.
     */
    private suspend fun lakukanPencarian(query: String, tab: ExploreSearchTab) {
        val qParam = query.trim().ifBlank { null }
        val kategori = _uiState.value.selectedCategories.toList().ifEmpty { null }
        _uiState.update { it.copy(isLoading = true, isSearchActive = true, hasSearchError = false) }

        try {
            when (tab) {
                ExploreSearchTab.ForYou -> {
                    val response = apiPencarian.searchSemua(qParam, "semua", kategori)
                    if (!response.isSuccessful) {
                        _uiState.update { it.copy(hasSearchError = true) }
                        return
                    }

                    val body = response.body()?.data
                    val accounts = body?.pengguna.orEmpty().map { it.toAccountItem() }
                    val rawKarya = body?.karya.orEmpty()
                    val posts = rawKarya.map { it.toMediaGridItem() }
                    val feedList = rawKarya.map { it.toFeedItem() }
                    val exhibits = body?.pameran.orEmpty().map { it.toExhibitItem() }

                    _uiState.update {
                        it.copy(
                            resultAccounts = accounts,
                            resultPosts = posts,
                            resultExhibits = exhibits,
                            feedPosts = if (feedList.isNotEmpty()) feedList else it.feedPosts,
                            currentPostsPage = 1,
                            canLoadMorePosts = false,
                        )
                    }
                }

                ExploreSearchTab.Accounts -> {
                    val response = apiPencarian.searchPengguna(qParam)
                    if (!response.isSuccessful) {
                        _uiState.update { it.copy(hasSearchError = true) }
                        return
                    }

                    val accounts = response.body()?.data?.data.orEmpty().map { it.toAccountItem() }
                    _uiState.update {
                        it.copy(
                            resultAccounts = accounts,
                            canLoadMorePosts = false,
                        )
                    }
                }

                ExploreSearchTab.Posts -> {
                    val response = apiPencarian.searchKarya(qParam, page = 1, kategori = kategori)
                    if (!response.isSuccessful) {
                        _uiState.update { it.copy(hasSearchError = true) }
                        return
                    }

                    val paginated = response.body()?.data
                    val rawKarya = paginated?.data.orEmpty()
                    val posts = rawKarya.map { it.toMediaGridItem() }
                    val feedList = rawKarya.map { it.toFeedItem() }
                    val hasMore = paginated != null && paginated.currentPage < paginated.lastPage

                    _uiState.update {
                        it.copy(
                            resultPosts = posts,
                            feedPosts = if (feedList.isNotEmpty()) feedList else it.feedPosts,
                            currentPostsPage = 1,
                            canLoadMorePosts = hasMore,
                        )
                    }
                }

                ExploreSearchTab.Exhibits -> {
                    val response = apiPencarian.searchPameran(qParam, kategori = kategori)
                    if (!response.isSuccessful) {
                        _uiState.update { it.copy(hasSearchError = true) }
                        return
                    }

                    val exhibits = response.body()?.data?.data.orEmpty().map { it.toExhibitItem() }
                    _uiState.update {
                        it.copy(
                            resultExhibits = exhibits,
                            canLoadMorePosts = false,
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(hasSearchError = true) }
        } finally {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    /**
     * Memuat halaman postingan discovery berikutnya dengan parameter `exclude` (maks. 50 ID) serta
     * fallback halaman 1/`refresh = true`, lalu menggabungkan item unik ke daftar yang ada.
     */
    fun loadMorePostsChunk() {
        val currentState = _uiState.value
        if (currentState.isShowingResults ||
            currentState.isLoading ||
            currentState.isLoadingMorePosts ||
            !currentState.canLoadMorePosts
        ) {
            return
        }

        viewModelScope.launch(dispatcher) {
            _uiState.update { it.copy(isLoadingMorePosts = true) }
            val nextPage = currentState.currentPostsPage + 1
            val currentSeen = currentState.seenMediaIds + currentState.discoveryMedia.map { it.id }.toSet()
            val excludeParam = if (currentSeen.isNotEmpty()) currentSeen.take(50).joinToString(",") else null
            val kategori = currentState.selectedCategories.toList().ifEmpty { null }

            try {
                var response = apiPencarian.searchKarya(
                    query = null,
                    tipe = "karya",
                    page = nextPage,
                    exclude = excludeParam,
                    kategori = kategori,
                )
                var rawKarya = if (response.isSuccessful) {
                    response.body()?.data?.data.orEmpty()
                } else {
                    emptyList()
                }

                if (rawKarya.isEmpty()) {
                    val fallbackRes = apiPencarian.searchKarya(
                        query = null,
                        tipe = "karya",
                        page = 1,
                        exclude = excludeParam,
                        kategori = kategori,
                    )
                    if (fallbackRes.isSuccessful) {
                        rawKarya = fallbackRes.body()?.data?.data.orEmpty()
                    }
                }

                if (rawKarya.isEmpty()) {
                    val freshRes = apiPencarian.searchKarya(
                        query = null,
                        tipe = "karya",
                        page = 1,
                        refresh = true,
                        kategori = kategori,
                    )
                    if (freshRes.isSuccessful) {
                        rawKarya = freshRes.body()?.data?.data.orEmpty().shuffled()
                    }
                }

                val existingIds = currentState.discoveryMedia.map { it.id }.toSet()
                val newMedia = rawKarya
                    .map { it.toMediaGridItem() }
                    .filterNot { it.id in existingIds }
                val newFeed = rawKarya
                    .filterNot { it.idKarya in existingIds }
                    .map { it.toFeedItem() }

                if (newMedia.isNotEmpty()) {
                    val updatedSeen = currentState.seenMediaIds + newMedia.map { it.id }.toSet()

                    _uiState.update {
                        it.copy(
                            isLoadingMorePosts = false,
                            canLoadMorePosts = true,
                            currentPostsPage = nextPage,
                            seenMediaIds = updatedSeen,
                            resultPosts = (it.resultPosts + newMedia).distinctBy { item -> item.id },
                            discoveryMedia = (it.discoveryMedia + newMedia).distinctBy { item -> item.id },
                            feedPosts = (it.feedPosts + newFeed).distinctBy { item -> item.id },
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoadingMorePosts = false, canLoadMorePosts = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMorePosts = false) }
            }
        }
    }

    /**
     * Menambahkan akun yang diklik ke urutan teratas daftar pencarian terbaru (maks. 10 item unik).
     */
    fun onAccountClicked(account: ExploreAccountItem) {
        _uiState.update { state ->
            val newEntry = RecentSearchItem.Account(
                id = account.id,
                username = if (account.username.startsWith("@")) account.username else "@${account.username}",
                fullName = account.fullName,
                avatarUrl = account.avatarUrl,
            )
            val updated = (listOf(newEntry) + state.recentSearches.filterNot { it.id == account.id }).take(10)
            state.copy(recentSearches = updated)
        }
    }

    /**
     * Menghapus item dari daftar pencarian terbaru dan menyinkronkan perubahan ke `historyStore`
     * jika item berupa query teks.
     */
    fun removeRecentSearch(item: RecentSearchItem) {
        val remaining = _uiState.value.recentSearches.filterNot { it.id == item.id }
        _uiState.update { it.copy(recentSearches = remaining) }

        if (item is RecentSearchItem.Query) {
            historyStore.save(activeUserId, remaining.filterIsInstance<RecentSearchItem.Query>().map { it.query })
        }
    }

    /**
     * Menambahkan query ke posisi teratas riwayat pencarian (maks. 10, dedup case-insensitive)
     * dan menyimpannya ke `historyStore`.
     */
    private fun simpanRiwayat(query: String) {
        val entry = RecentSearchItem.Query(id = "query:$query", query = query)
        val updated = (
            listOf(entry) + _uiState.value.recentSearches.filterNot {
                it is RecentSearchItem.Query && it.query.equals(query, ignoreCase = true)
            }
        ).take(10)

        _uiState.update { it.copy(recentSearches = updated) }
        historyStore.save(activeUserId, updated.filterIsInstance<RecentSearchItem.Query>().map { it.query })
    }

    /**
     * Memuat daftar kategori filter dari `loadCategories` dan memperbarui state bila tidak kosong.
     */
    private fun muatKategori() {
        viewModelScope.launch(dispatcher) {
            val kategori = try {
                loadCategories()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }

            if (kategori.isNotEmpty()) {
                _uiState.update { it.copy(availableCategories = kategori) }
            }
        }
    }

    private fun KaryaItemModel.toMediaGridItem(): MediaGridItem {
        return MediaGridItem(
            id = idKarya,
            title = judul,
            imageUrl = fileUrl ?: file,
        )
    }

    private fun KaryaItemModel.toFeedItem(): PostsFeedItem {
        val author = pengguna?.namaPanggilan ?: pengguna?.nama ?: AppStrings.get(R.string.common_creator)
        val relativeTime = DateFormatter.formatRelativeTime(createdAt)
        val videoPost = jenis.equals("video", ignoreCase = true)
        return PostsFeedItem(
            id = idKarya,
            username = if (author.startsWith("@")) author else "@$author",
            userId = pengguna?.idPengguna ?: idPengguna,
            userAvatarUrl = pengguna?.fotoProfil,
            title = judul,
            timestampText = relativeTime,
            description = deskripsi ?: "",
            imageUrl = fileUrl ?: file,
            isVideo = videoPost,
            pameranId = idPameran?.toString(),
            aspectRatio = if (videoPost) 16f / 9f else 4f / 5f,
        )
    }

    private fun PameranItemModel.toExhibitItem(): ExhibitItem {
        return ExhibitItem(
            id = idPameran.toString(),
            title = judul,
            bannerUrl = banner,
        )
    }

    private fun UserModel.toAccountItem(): ExploreAccountItem {
        return ExploreAccountItem(
            id = idPengguna ?: "",
            username = namaPanggilan ?: "",
            fullName = nama ?: "",
            avatarUrl = fotoProfil,
        )
    }
}
