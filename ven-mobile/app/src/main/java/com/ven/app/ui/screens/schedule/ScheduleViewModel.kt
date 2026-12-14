package com.ven.app.ui.screens.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.TanggapiUndanganRequest
import com.ven.app.data.api.models.UndanganItemModel
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ScheduleViewModel(
    private val apiUndangan: ApiUndangan = ApiUndangan,
    autoLoad: Boolean = true,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ScheduleUiState(isLoading = autoLoad)
    )
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    private var activeUserId: String? = null

    init {
        if (autoLoad) {
            loadSchedules()
        }
    }

    /**
     * Menyiapkan daftar jadwal untuk `userId`; mereset state bila pengguna berganti, atau memuat
     * ulang jika seluruh kategori jadwal masih kosong dan tidak sedang loading.
     */
    fun onSessionReady(userId: String) {
        if (userId.isBlank()) return
        if (activeUserId != userId) {
            activeUserId = userId
            _uiState.value = ScheduleUiState(isLoading = true)
            loadSchedules(isRefresh = false)
        } else if (_uiState.value.approvedItems.isEmpty() &&
            _uiState.value.waitingItems.isEmpty() &&
            _uiState.value.requestItems.isEmpty() &&
            !_uiState.value.isLoading
        ) {
            loadSchedules(isRefresh = false)
        }
    }

    /**
     * Menghapus ID pengguna aktif dan mereset seluruh state jadwal ke kondisi awal.
     */
    fun resetSession() {
        activeUserId = null
        _uiState.value = ScheduleUiState(isLoading = false)
    }

    fun selectTab(tab: ScheduleTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectEventDetail(item: ScheduleEventItem?) {
        _uiState.update { it.copy(activeEventDetail = item) }
    }

    fun selectRequestDetail(item: ScheduleRequestItem?) {
        _uiState.update { it.copy(activeRequestDetail = item) }
    }

    fun dismissDetail() {
        _uiState.update {
            it.copy(
                activeEventDetail = null,
                activeRequestDetail = null,
            )
        }
    }

    /**
     * Mengaktifkan indikator penyegaran dan memuat ulang seluruh jadwal undangan dari API.
     */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadSchedules(isRefresh = true)
    }

    /**
     * Mengambil undangan sebagai pengundang dan penyelenggara secara paralel, lalu memilahnya
     * tanpa duplikasi ke kategori disetujui, menunggu, permintaan masuk, atau riwayat.
     */
    fun loadSchedules(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (!isRefresh) {
                _uiState.update { it.copy(isLoading = true) }
            }

            val pengundangDeferred = async { apiUndangan.getUndangan(sebagai = "pengundang") }
            val penyelenggaraDeferred = async { apiUndangan.getUndangan(sebagai = "penyelenggara") }

            val pengundangResult = pengundangDeferred.await()
            val penyelenggaraResult = penyelenggaraDeferred.await()

            val pengundangList = pengundangResult.getOrNull()?.data ?: emptyList()
            val penyelenggaraList = penyelenggaraResult.getOrNull()?.data ?: emptyList()

            val approved = mutableListOf<ScheduleEventItem>()
            val waiting = mutableListOf<ScheduleEventItem>()
            val requests = mutableListOf<ScheduleRequestItem>()
            val history = mutableListOf<ScheduleEventItem>()

            // Undangan yang diajukan user (sebagai pengundang)
            for (u in pengundangList) {
                val isExpired = isSessionEnded(u)
                val status = u.status.lowercase()

                if (isExpired || status == "ditolak" || status == "dibatalkan") {
                    history.add(mapToEventItem(u, isExpired = isExpired))
                } else if (status == "disetujui") {
                    approved.add(mapToEventItem(u, isExpired = false))
                } else if (status == "diproses") {
                    waiting.add(mapToEventItem(u, isExpired = false))
                }
            }

            // Undangan masuk untuk pameran user (sebagai penyelenggara)
            for (u in penyelenggaraList) {
                val isExpired = isSessionEnded(u)
                val status = u.status.lowercase()

                if (isExpired || status == "ditolak" || status == "dibatalkan") {
                    if (history.none { it.id == u.idUndangan.toString() }) {
                        history.add(mapToEventItem(u, isExpired = isExpired))
                    }
                } else if (status == "disetujui") {
                    if (approved.none { it.id == u.idUndangan.toString() }) {
                        approved.add(mapToEventItem(u, isExpired = false))
                    }
                } else if (status == "diproses") {
                    requests.add(mapToRequestItem(u))
                }
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    approvedItems = approved,
                    waitingItems = waiting,
                    requestItems = requests,
                    historyItems = history,
                )
            }
        }
    }

    /**
     * Menyetujui permintaan undangan melalui API, memindahkannya ke daftar disetujui,
     * dan menutup modal detail aktif.
     */
    fun approveRequest(request: ScheduleRequestItem) {
        viewModelScope.launch {
            val result = apiUndangan.tanggapiUndangan(
                id = request.id,
                request = TanggapiUndanganRequest(status = "disetujui")
            )

            if (result.isSuccess) {
                val updatedModel = result.getOrNull()
                val updatedRequests = _uiState.value.requestItems.filterNot { it.id == request.id }
                val approvedEvent = if (updatedModel != null) {
                    mapToEventItem(updatedModel, isExpired = false)
                } else {
                    ScheduleEventItem(
                        id = request.id,
                        title = request.exhibitTitle ?: request.requesterName,
                        dateText = request.dateText,
                        timeText = request.timeText,
                        fullDateFormatted = request.fullDateFormatted,
                        bannerRes = request.bannerRes,
                        bannerUrl = request.bannerUrl,
                        exhibitId = request.exhibitId,
                        isApproved = true,
                        status = "disetujui",
                        note = request.note,
                        durationMinutes = request.durationMinutes,
                    )
                }
                val updatedApproved = listOf(approvedEvent) + _uiState.value.approvedItems

                _uiState.update {
                    it.copy(
                        requestItems = updatedRequests,
                        approvedItems = updatedApproved,
                        activeRequestDetail = null,
                        userFeedbackMessage = "Undangan disetujui",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        userFeedbackMessage = result.exceptionOrNull()?.message ?: "Gagal menyetujui permintaan",
                    )
                }
            }
        }
    }

    /**
     * Menolak permintaan undangan beserta catatan opsional, memindahkannya ke riwayat,
     * dan menutup modal detail aktif.
     */
    fun rejectRequest(request: ScheduleRequestItem, note: String? = null) {
        viewModelScope.launch {
            val result = apiUndangan.tanggapiUndangan(
                id = request.id,
                request = TanggapiUndanganRequest(status = "ditolak", catatan = note)
            )

            if (result.isSuccess) {
                val updatedRequests = _uiState.value.requestItems.filterNot { it.id == request.id }
                val rejectedEvent = ScheduleEventItem(
                    id = request.id,
                    title = request.exhibitTitle ?: request.requesterName,
                    dateText = request.dateText,
                    timeText = request.timeText,
                    fullDateFormatted = request.fullDateFormatted,
                    bannerRes = request.bannerRes,
                    bannerUrl = request.bannerUrl,
                    exhibitId = request.exhibitId,
                    isApproved = false,
                    status = "ditolak",
                    note = note ?: request.note,
                    durationMinutes = request.durationMinutes,
                )
                val updatedHistory = listOf(rejectedEvent) + _uiState.value.historyItems

                _uiState.update {
                    it.copy(
                        requestItems = updatedRequests,
                        historyItems = updatedHistory,
                        activeRequestDetail = null,
                        userFeedbackMessage = "Permintaan ditolak",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        userFeedbackMessage = result.exceptionOrNull()?.message ?: "Gagal menolak permintaan",
                    )
                }
            }
        }
    }

    /**
     * Membatalkan undangan melalui API, menghapusnya dari daftar aktif, dan memindahkannya ke
     * riwayat dengan status `"dibatalkan"` serta menonaktifkan akses masuk.
     */
    fun cancelInvitation(event: ScheduleEventItem, reason: String? = null) {
        viewModelScope.launch {
            val result = apiUndangan.batalUndangan(id = event.id, alasan = reason)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        approvedItems = it.approvedItems.filterNot { item -> item.id == event.id },
                        waitingItems = it.waitingItems.filterNot { item -> item.id == event.id },
                        historyItems = listOf(event.copy(status = "dibatalkan", isApproved = false, bisaMasuk = false)) + it.historyItems,
                        activeEventDetail = null,
                        userFeedbackMessage = "Sesi ruang privat dibatalkan.",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        userFeedbackMessage = result.exceptionOrNull()?.message ?: "Gagal membatalkan sesi.",
                    )
                }
            }
        }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(userFeedbackMessage = null) }
    }

    private fun mapToEventItem(u: UndanganItemModel, isExpired: Boolean): ScheduleEventItem {
        val bannerUrl = u.ruangan?.pameran?.banner
        val exhibitTitle = u.ruangan?.pameran?.judul ?: "Diskusi Pameran"
        val exhibitId = u.ruangan?.pameran?.idPameran?.toString()
        val isApproved = u.status.equals("disetujui", ignoreCase = true)

        return ScheduleEventItem(
            id = u.idUndangan.toString(),
            title = exhibitTitle,
            dateText = DateFormatter.formatScheduleDate(u.waktu),
            timeText = DateFormatter.formatScheduleTime(u.waktu),
            fullDateFormatted = DateFormatter.formatScheduleFull(u.waktu),
            bannerRes = R.drawable.poster_1,
            bannerUrl = bannerUrl,
            exhibitId = exhibitId,
            roomId = u.ruangan?.idRuangan ?: u.idRuangan,
            isApproved = isApproved,
            status = u.status,
            note = u.catatan,
            durationMinutes = u.durasiMenit,
            bisaMasuk = u.bisaMasuk,
            isExpired = isExpired,
            isReminderDue = isApproved && DateFormatter.isReminderDue(u.waktu, u.kadaluarsaPada),
        )
    }

    /**
     * Sesi dianggap berakhir segera setelah jendela berakhir (`jendelaBerakhir` atau `waktu + durasiMenit`)
     * terlewati, bukan menunggu tengah malam — sehingga sesi yang sudah selesai langsung pindah ke Riwayat.
     */
    private fun isSessionEnded(u: UndanganItemModel): Boolean {
        val now = java.time.Instant.now()
        // 1. Cek jendelaBerakhir dari backend jika tersedia
        if (!u.jendelaBerakhir.isNullOrBlank()) {
            val endInstant = runCatching { java.time.OffsetDateTime.parse(u.jendelaBerakhir).toInstant() }.getOrNull()
                ?: runCatching { java.time.Instant.parse(u.jendelaBerakhir) }.getOrNull()
            if (endInstant != null) return now.isAfter(endInstant)
        }
        // 2. Fallback: waktu + durasiMenit
        if (!u.waktu.isNullOrBlank()) {
            val startInstant = runCatching { java.time.OffsetDateTime.parse(u.waktu).toInstant() }.getOrNull()
                ?: runCatching { java.time.Instant.parse(u.waktu) }.getOrNull()
            if (startInstant != null) {
                val endInstant = startInstant.plusSeconds(u.durasiMenit.coerceAtLeast(15).toLong() * 60L)
                return now.isAfter(endInstant)
            }
        }
        return DateFormatter.isExpiredAtMidnight(u.waktu, u.kadaluarsaPada)
    }

    private fun mapToRequestItem(u: UndanganItemModel): ScheduleRequestItem {
        val requesterName = u.pengguna?.namaPanggilan?.ifBlank { null }
            ?: u.pengguna?.nama?.ifBlank { null }
            ?: "Kreator"
        val bannerUrl = u.ruangan?.pameran?.banner
        val exhibitTitle = u.ruangan?.pameran?.judul ?: "Pameran"
        val exhibitId = u.ruangan?.pameran?.idPameran?.toString()

        return ScheduleRequestItem(
            id = u.idUndangan.toString(),
            requesterName = requesterName,
            dateText = DateFormatter.formatScheduleDate(u.waktu),
            timeText = DateFormatter.formatScheduleTime(u.waktu),
            fullDateFormatted = DateFormatter.formatScheduleFull(u.waktu),
            note = u.catatan ?: "",
            durationMinutes = u.durasiMenit,
            bannerRes = R.drawable.poster_1,
            bannerUrl = bannerUrl,
            exhibitId = exhibitId,
            exhibitTitle = exhibitTitle,
            requesterAvatarUrl = u.pengguna?.fotoProfil,
        )
    }
}
