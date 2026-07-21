package com.android.feature.roombooking.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.usecase.CancelRoomBookingUseCase
import com.android.feature.roombooking.domain.usecase.GetBookableRoomsUseCase
import com.android.feature.roombooking.domain.usecase.GetMyBookingsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RoomBookingListViewModel(
    private val getBookableRooms: GetBookableRoomsUseCase,
    private val getMyBookings: GetMyBookingsUseCase,
    private val cancelBooking: CancelRoomBookingUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RoomBookingListUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so trySend never silently drops an effect while no collector is suspended yet.
    private val _effect = Channel<RoomBookingListEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        loadRooms(refresh = false)
    }

    fun selectTab(tab: RoomBookingTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        // Lazy-load bookings the first time (and pick up the invalidated cache after a create/cancel).
        if (tab == RoomBookingTab.MY_BOOKINGS) loadBookings(refresh = false)
    }

    fun onRoomQueryChange(query: String) {
        _uiState.update { it.copy(roomQuery = query) }
    }

    fun onStatusFilterChange(filter: BookingStatus?) {
        _uiState.update { it.copy(statusFilter = filter) }
    }

    fun openRoom(roomId: String) {
        _effect.trySend(RoomBookingListEffect.NavigateToCreate(roomId))
    }

    /** Refreshes whichever tab is active. */
    fun refresh() {
        when (_uiState.value.selectedTab) {
            RoomBookingTab.ROOMS -> loadRooms(refresh = true)
            RoomBookingTab.MY_BOOKINGS -> loadBookings(refresh = true)
        }
    }

    fun retry() = refresh()

    fun openBooking(booking: RoomBooking) {
        _uiState.update { it.copy(selectedBooking = booking) }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(selectedBooking = null) }
    }

    fun cancelSelectedBooking() {
        val booking = _uiState.value.selectedBooking ?: return
        viewModelScope.launch {
            cancelBooking(booking.id).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(cancelling = true) }

                    is Resource.Success -> {
                        _uiState.update { it.copy(cancelling = false, selectedBooking = null) }
                        _effect.trySend(RoomBookingListEffect.ShowToast("Peminjaman dibatalkan"))
                        loadBookings(refresh = true)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(cancelling = false) }
                        _effect.trySend(
                            RoomBookingListEffect.ShowToast(result.message ?: "Gagal membatalkan peminjaman")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadRooms(refresh: Boolean) {
        viewModelScope.launch {
            getBookableRooms(forceRefresh = refresh).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            roomsLoading = !refresh && it.rooms.isEmpty(),
                            roomsRefreshing = refresh,
                            roomsError = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            roomsLoading = false,
                            roomsRefreshing = false,
                            rooms = result.data.orEmpty(),
                            roomsError = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(roomsLoading = false, roomsRefreshing = false, roomsError = result.message)
                        }
                        _effect.trySend(
                            RoomBookingListEffect.ShowToast(result.message ?: "Gagal memuat ruangan")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadBookings(refresh: Boolean) {
        viewModelScope.launch {
            getMyBookings(forceRefresh = refresh).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            bookingsLoading = !refresh && it.bookings.isEmpty(),
                            bookingsRefreshing = refresh,
                            bookingsError = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            bookingsLoading = false,
                            bookingsRefreshing = false,
                            bookings = result.data.orEmpty(),
                            bookingsError = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                bookingsLoading = false,
                                bookingsRefreshing = false,
                                bookingsError = result.message,
                            )
                        }
                        _effect.trySend(
                            RoomBookingListEffect.ShowToast(result.message ?: "Gagal memuat peminjaman")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
