package com.android.feature.roombooking.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.MAX_BOOKING_SLOTS
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.buildBookingSlots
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
import java.time.temporal.ChronoUnit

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
        val startTime = parseTime(state.startTime)
        val endTime = parseTime(state.endTime)
        // Only the first day can be in the past — every later slot starts a full day further out.
        val firstStart = if (startDate != null && startTime != null) {
            LocalDateTime.of(startDate, startTime)
        } else {
            null
        }
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val maxDate = today.plusYears(1)
        val dayCount = if (startDate != null && endDate != null && !endDate.isBefore(startDate)) {
            ChronoUnit.DAYS.between(startDate, endDate) + 1
        } else {
            0L
        }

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
            firstStart != null && firstStart.isBefore(now) -> "Waktu mulai sudah lewat"
            else -> null
        }
        val endDateError = when {
            state.endDate.isBlank() -> "Pilih tanggal selesai"
            startDate != null && endDate != null && endDate.isBefore(startDate) -> "Tidak boleh sebelum tanggal mulai"
            endDate != null && endDate.isAfter(maxDate) -> "Maksimal 1 tahun ke depan"
            dayCount > MAX_BOOKING_SLOTS -> "Maksimal $MAX_BOOKING_SLOTS hari sekali ajukan"
            else -> null
        }
        // Every day in the range reuses this same clock window, so the end time has to be later than
        // the start time even when the booking spans several days — it is never an overnight span.
        val endTimeError = when {
            state.endTime.isBlank() -> "Pilih jam selesai"
            startTime != null && endTime != null && !endTime.isAfter(startTime) -> "Harus setelah jam mulai"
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
            room == null || startDate == null || endDate == null || startTime == null || endTime == null
        ) {
            return
        }

        // The API takes one slot per booking, so the inclusive range is expanded into a slot per day
        // (as web and iOS do). Sending a single (startDate → endDate) window would instead reserve
        // the room continuously through every night in between, and produce one uncancellable row.
        val slots = buildBookingSlots(startDate, endDate, startTime, endTime)
        if (slots.isEmpty()) return

        viewModelScope.launch {
            createBooking(
                roomId = room.id,
                purpose = state.purpose.trim(),
                slots = slots,
            ).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(submitting = true) }

                    is Resource.Success -> {
                        _uiState.update { it.copy(submitting = false) }
                        val message = if (slots.size > 1) {
                            "${slots.size} peminjaman berhasil diajukan"
                        } else {
                            "Peminjaman berhasil diajukan"
                        }
                        _effect.trySend(RoomBookingCreateEffect.ShowToast(message))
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

    /** Parses an `HH:mm` time, or null if blank/invalid. */
    private fun parseTime(time: String): LocalTime? =
        if (time.isBlank()) null else try {
            LocalTime.parse(time)
        } catch (_: Exception) {
            null
        }

    private companion object {
        const val MAX_PURPOSE = 500
    }
}
