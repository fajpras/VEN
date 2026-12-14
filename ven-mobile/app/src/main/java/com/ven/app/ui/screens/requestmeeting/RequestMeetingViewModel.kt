package com.ven.app.ui.screens.requestmeeting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiPameran
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.CreateUndanganRequest
import com.ven.app.util.DateFormatter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface RequestMeetingEvent {
    data object RequestSuccess : RequestMeetingEvent
}

class RequestMeetingViewModel(
    private val apiUndangan: ApiUndangan = ApiUndangan,
    private val apiPameran: ApiPameran = ApiPameran,
    today: LocalDate = LocalDate.now(),
) : ViewModel() {

    private val initialMonth = YearMonth.from(today)
    private val initialDate = today
    private var currentTargetId: String? = null
    private var isTargetPameran: Boolean = false

    private val _uiState = MutableStateFlow(
        RequestMeetingUiState(
            visibleMonth = initialMonth,
            selectedDate = initialDate,
            selectedDateText = DateFormatter.formatRequestMeetingDate(initialDate),
            monthTitleText = DateFormatter.formatMonthYear(initialMonth),
            calendarDays = buildMonthGrid(initialMonth, initialDate),
        )
    )
    val uiState: StateFlow<RequestMeetingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<RequestMeetingEvent>()
    val events: SharedFlow<RequestMeetingEvent> = _events.asSharedFlow()

    /**
     * Menetapkan ID target karya/pameran (mengabaikan jika sama dan tidak kosong) lalu memuat detailnya.
     */
    fun setTargetId(targetId: String?) {
        if (targetId == currentTargetId && !targetId.isNullOrBlank()) return
        currentTargetId = targetId
        if (targetId.isNullOrBlank()) return

        loadTargetDetails(targetId)
    }

    /**
     * Memuat detail target secara berjenjang: mencoba sebagai karya terlebih dahulu beserta
     * pameran terkait/pemiliknya, lalu fallback memuat sebagai pameran (`isTargetPameran = true`).
     */
    private fun loadTargetDetails(targetId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            isTargetPameran = false

            // 1. Coba muat sebagai Karya (UUID) terlebih dahulu (dipanggil dari PostCard)
            val karyaRes = apiPameran.getKarya(targetId)
            val karya = karyaRes.getOrNull()
            if (karyaRes.isSuccess && karya != null) {
                val pameran = karya.pameran
                if (pameran != null) {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            pameranId = pameran.idPameran,
                            pameranTitle = pameran.judul,
                            bannerUrl = pameran.banner,
                            bannerColor = pameran.warna,
                        )
                    }
                    return@launch
                } else if (!karya.idPameran.isNullOrBlank()) {
                    val pamRes = apiPameran.getPameran(karya.idPameran)
                    val p = pamRes.getOrNull()
                    if (p != null) {
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                pameranId = p.idPameran,
                                pameranTitle = p.judul,
                                bannerUrl = p.banner,
                                bannerColor = p.warna,
                            )
                        }
                        return@launch
                    }
                } else if (!karya.idPengguna.isNullOrBlank()) {
                    val userPamRes = apiPameran.getPameranByUser(karya.idPengguna)
                    val latestPameran = userPamRes.getOrNull()?.firstOrNull()
                    if (latestPameran != null) {
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                pameranId = latestPameran.idPameran,
                                pameranTitle = latestPameran.judul,
                                bannerUrl = latestPameran.banner,
                                bannerColor = latestPameran.warna,
                            )
                        }
                        return@launch
                    }
                }

                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        pameranTitle = karya.judul,
                        bannerUrl = karya.fileUrl ?: karya.file,
                    )
                }
                return@launch
            }

            // 2. Jika bukan Karya, coba muat sebagai Pameran (UUID)
            val pamRes = apiPameran.getPameran(targetId)
            val pameran = pamRes.getOrNull()
            if (pamRes.isSuccess && pameran != null) {
                isTargetPameran = true
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        pameranId = pameran.idPameran,
                        pameranTitle = pameran.judul,
                        bannerUrl = pameran.banner,
                        bannerColor = pameran.warna,
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = false) }
        }
    }

    /**
     * Memilih tanggal rapat pada bulan yang sedang tampil dan membangun ulang grid kalender.
     */
    fun onDaySelected(day: CalendarDay) {
        if (!day.isCurrentMonth) return
        _uiState.update { current ->
            val newSelectedDate = day.date
            current.copy(
                selectedDate = newSelectedDate,
                selectedDateText = DateFormatter.formatRequestMeetingDate(newSelectedDate),
                calendarDays = buildMonthGrid(current.visibleMonth, newSelectedDate),
            )
        }
    }

    /**
     * Menggeser tampilan kalender ke satu bulan sebelumnya dan memperbarui grid hari.
     */
    fun onPrevMonth() {
        _uiState.update { current ->
            val prevMonth = current.visibleMonth.minusMonths(1)
            current.copy(
                visibleMonth = prevMonth,
                monthTitleText = DateFormatter.formatMonthYear(prevMonth),
                calendarDays = buildMonthGrid(prevMonth, current.selectedDate),
            )
        }
    }

    /**
     * Menggeser tampilan kalender ke satu bulan berikutnya dan memperbarui grid hari.
     */
    fun onNextMonth() {
        _uiState.update { current ->
            val nextMonth = current.visibleMonth.plusMonths(1)
            current.copy(
                visibleMonth = nextMonth,
                monthTitleText = DateFormatter.formatMonthYear(nextMonth),
                calendarDays = buildMonthGrid(nextMonth, current.selectedDate),
            )
        }
    }

    fun onHourChange(hour: String) {
        val sanitized = hour.take(2).filter { it.isDigit() }
        _uiState.update { it.copy(hourText = sanitized) }
    }

    fun onMinuteChange(minute: String) {
        val sanitized = minute.take(2).filter { it.isDigit() }
        _uiState.update { it.copy(minuteText = sanitized) }
    }

    fun onDurationSelected(minutes: Int) {
        if (minutes in listOf(30, 45, 60)) {
            _uiState.update { it.copy(selectedDurationMinutes = minutes) }
        }
    }

    fun onMessageChange(message: String) {
        _uiState.update { it.copy(message = message, validationError = null) }
    }

    /**
     * Memvalidasi waktu rapat (valid dan bukan masa lalu) serta catatan minimal 5 karakter, lalu
     * mengirim undangan ruang privat ke `apiUndangan.createUndangan` dengan waktu ISO offset.
     */
    fun sendRequest(overrideTargetId: String? = null) {
        val current = _uiState.value
        if (current.hourText.isBlank() || current.minuteText.isBlank()) {
            _uiState.update { it.copy(validationError = RequestMeetingValidationError.TimeNotSet) }
            return
        }

        val hourVal = current.hourText.toIntOrNull()
        val minuteVal = current.minuteText.toIntOrNull()
        if (hourVal == null || minuteVal == null || hourVal !in 0..23 || minuteVal !in 0..59) {
            _uiState.update { it.copy(validationError = RequestMeetingValidationError.InvalidSchedule) }
            return
        }

        val scheduledDateTime = current.selectedDate.atTime(hourVal, minuteVal)

        if (scheduledDateTime.isBefore(LocalDateTime.now())) {
            _uiState.update { it.copy(validationError = RequestMeetingValidationError.InvalidSchedule) }
            return
        }

        val trimmedMessage = current.message.trim()
        if (trimmedMessage.length < 5) {
            _uiState.update { it.copy(validationError = RequestMeetingValidationError.MessageRequired) }
            return
        }

        val zonedDateTime = scheduledDateTime.atZone(ZoneId.systemDefault())
            .toOffsetDateTime()
            .withSecond(0)
            .withNano(0)
        val formattedWaktu = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(zonedDateTime)
        val target = overrideTargetId ?: currentTargetId

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, validationError = null, submitErrorText = null) }

            val request = if (isTargetPameran && !target.isNullOrBlank()) {
                CreateUndanganRequest(
                    idPameran = target,
                    waktu = formattedWaktu,
                    durasiMenit = current.selectedDurationMinutes,
                    catatan = trimmedMessage,
                )
            } else {
                CreateUndanganRequest(
                    idKarya = target?.ifBlank { null },
                    waktu = formattedWaktu,
                    durasiMenit = current.selectedDurationMinutes,
                    catatan = trimmedMessage,
                )
            }

            val result = apiUndangan.createUndangan(request)
            if (result.isSuccess) {
                _uiState.update { it.copy(isSending = false) }
                _events.emit(RequestMeetingEvent.RequestSuccess)
            } else {
                val errorMsg = result.exceptionOrNull()?.message
                    ?: AppStrings.get(R.string.request_meeting_error_send_failed)
                _uiState.update { it.copy(isSending = false, submitErrorText = errorMsg) }
            }
        }
    }
}
