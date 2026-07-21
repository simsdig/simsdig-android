package com.android.feature.roombooking.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.usecase.CreateRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.GetBookableRoomsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RoomBookingCreateViewModel(
    private val getBookableRooms: GetBookableRoomsUseCase,
    private val createBooking: CreateRoomBookingUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RoomBookingCreateUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so a same-frame ShowToast + NavigateToBookings pair is never dropped waiting for a
    // receiver (a rendezvous Channel silently drops trySend calls with no receiver suspended yet).
    private val _effect = Channel<RoomBookingCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false

    /** Called once with the room tapped on the list; pre-selects it in the dropdown. */
    fun start(roomId: String) {
        if (started) return
        started = true
        loadRooms(preselectId = roomId)
    }

    fun onRoomChange(room: Room) = _uiState.update { it.copy(selectedRoom = room, roomError = null) }

    /**
     * Changing the start date also pulls the end date forward when it would otherwise land before
     * the new start (including the common case where it was still blank) — so a same-day booking
     * needs no extra taps, while a multi-day one still works by pushing the end date out further.
     */
    fun onStartDateChange(value: String) {
        _uiState.update {
            val endDate = if (it.endDate.isBlank() || it.endDate < value) value else it.endDate
            it.copy(startDate = value, endDate = endDate, startDateError = null, endDateError = null)
        }
    }

    fun onEndDateChange(value: String) = _uiState.update { it.copy(endDate = value, endDateError = null) }
    fun onStartTimeChange(value: String) = _uiState.update { it.copy(startTime = value, startTimeError = null) }
    fun onEndTimeChange(value: String) = _uiState.update { it.copy(endTime = value, endTimeError = null) }
    fun onPurposeChange(value: String) = _uiState.update { it.copy(purpose = value.take(MAX_PURPOSE), purposeError = null) }

    fun retryLoad() {
        if (_uiState.value.loadingRooms) return
        loadRooms(preselectId = _uiState.value.selectedRoom?.id)
    }

    fun submit() {
        val state = _uiState.value
        if (state.submitting) return

        val room = state.selectedRoom
        val startDate = parseDate(state.startDate)
        val endDate = parseDate(state.endDate)
        val start = parseDateTime(state.startDate, state.startTime)
        val end = parseDateTime(state.endDate, state.endTime)
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val maxDate = today.plusYears(1)

        // Per-field validation, decoupled so the message lands on the field it's about.
        val roomError = if (room == null) "Pilih ruangan" else null
        val startDateError = when {
            state.startDate.isBlank() -> "Pilih tanggal mulai"
            startDate != null && startDate.isBefore(today) -> "Tanggal mulai sudah lewat"
            startDate != null && startDate.isAfter(maxDate) -> "Maksimal 1 tahun ke depan"
            else -> null
        }
        val startTimeError = when {
            state.startTime.isBlank() -> "Pilih jam mulai"
            start != null && start.isBefore(now) -> "Waktu mulai sudah lewat"
            else -> null
        }
        val endDateError = when {
            state.endDate.isBlank() -> "Pilih tanggal selesai"
            startDate != null && endDate != null && endDate.isBefore(startDate) -> "Tidak boleh sebelum tanggal mulai"
            endDate != null && endDate.isAfter(maxDate) -> "Maksimal 1 tahun ke depan"
            else -> null
        }
        // Only flagged when the date order is otherwise valid, so a same-day booking still needs
        // end > start, while a later end date is always fine regardless of the clock time chosen.
        val endTimeError = when {
            state.endTime.isBlank() -> "Pilih jam selesai"
            endDateError == null && start != null && end != null && !end.isAfter(start) -> "Harus setelah waktu mulai"
            else -> null
        }
        val purposeError = if (state.purpose.isBlank()) "Isi keperluan peminjaman" else null

        _uiState.update {
            it.copy(
                roomError = roomError,
                startDateError = startDateError,
                startTimeError = startTimeError,
                endDateError = endDateError,
                endTimeError = endTimeError,
                purposeError = purposeError,
            )
        }

        if (roomError != null || startDateError != null || startTimeError != null ||
            endDateError != null || endTimeError != null || purposeError != null ||
            room == null || start == null || end == null
        ) {
            return
        }

        val startAt = toIso(start)
        val endAt = toIso(end)

        viewModelScope.launch {
            createBooking(
                roomId = room.id,
                purpose = state.purpose.trim(),
                startAt = startAt,
                endAt = endAt,
            ).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(submitting = true) }

                    is Resource.Success -> {
                        _uiState.update { it.copy(submitting = false) }
                        _effect.trySend(RoomBookingCreateEffect.ShowToast("Peminjaman berhasil diajukan"))
                        _effect.trySend(RoomBookingCreateEffect.NavigateToBookings)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(submitting = false) }
                        _effect.trySend(
                            RoomBookingCreateEffect.ShowToast(result.message ?: "Gagal mengajukan peminjaman")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadRooms(preselectId: String?) {
        viewModelScope.launch {
            getBookableRooms(forceRefresh = false).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(loadingRooms = it.rooms.isEmpty(), loadError = null)
                    }

                    is Resource.Success -> {
                        val rooms = result.data.orEmpty()
                        _uiState.update {
                            it.copy(
                                loadingRooms = false,
                                rooms = rooms,
                                selectedRoom = it.selectedRoom
                                    ?: rooms.firstOrNull { r -> r.id == preselectId }
                                    ?: rooms.firstOrNull(),
                                loadError = null,
                            )
                        }
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(loadingRooms = false, loadError = result.message) }
                        _effect.trySend(
                            RoomBookingCreateEffect.ShowToast(result.message ?: "Gagal memuat ruangan")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    /** Parses a `yyyy-MM-dd` date, or null if blank/invalid. */
    private fun parseDate(date: String): LocalDate? =
        if (date.isBlank()) null else try {
            LocalDate.parse(date)
        } catch (_: Exception) {
            null
        }

    /** Combines a `yyyy-MM-dd` date and `HH:mm` time into a LocalDateTime, or null if either is blank/invalid. */
    private fun parseDateTime(date: String, time: String): LocalDateTime? {
        if (date.isBlank() || time.isBlank()) return null
        return try {
            LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time))
        } catch (_: Exception) {
            null
        }
    }

    /** Serialises to an ISO-8601 offset date-time in the device's zone (e.g. 2026-07-25T08:00:00+07:00). */
    private fun toIso(dateTime: LocalDateTime): String =
        dateTime.atZone(ZoneId.systemDefault())
            .toOffsetDateTime()
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    private companion object {
        const val MAX_PURPOSE = 500
    }
}
