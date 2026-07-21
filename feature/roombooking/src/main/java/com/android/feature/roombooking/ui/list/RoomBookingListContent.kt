package com.android.feature.roombooking.ui.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.ui.components.BookingCard
import com.android.feature.roombooking.ui.components.BookingDetailBottomSheet
import com.android.feature.roombooking.ui.components.RoomCard

private data class StatusChip(val label: String, val status: BookingStatus?)

private val statusChips = listOf(
    StatusChip("Semua", null),
    StatusChip("Menunggu", BookingStatus.PENDING),
    StatusChip("Disetujui", BookingStatus.APPROVED),
    StatusChip("Ditolak", BookingStatus.REJECTED),
    StatusChip("Dibatalkan", BookingStatus.CANCELLED),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomBookingListContent(
    uiState: RoomBookingListUiState,
    onTabSelected: (RoomBookingTab) -> Unit,
    onRoomQueryChange: (String) -> Unit,
    onStatusFilterChange: (BookingStatus?) -> Unit,
    onRoomClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onBookingClick: (RoomBooking) -> Unit,
    onDismissSheet: () -> Unit,
    onCancelBooking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Peminjaman Ruangan",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                containerColor = BackgroundPaperLight,
                contentColor = Primary,
            ) {
                Tab(
                    selected = uiState.selectedTab == RoomBookingTab.ROOMS,
                    onClick = { onTabSelected(RoomBookingTab.ROOMS) },
                    selectedContentColor = Primary,
                    unselectedContentColor = TextSecondaryLight,
                    text = { Text("Ruangan", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                )
                Tab(
                    selected = uiState.selectedTab == RoomBookingTab.MY_BOOKINGS,
                    onClick = { onTabSelected(RoomBookingTab.MY_BOOKINGS) },
                    selectedContentColor = Primary,
                    unselectedContentColor = TextSecondaryLight,
                    text = { Text("Peminjaman Saya", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                )
            }

            when (uiState.selectedTab) {
                RoomBookingTab.ROOMS -> RoomsTab(
                    uiState = uiState,
                    onQueryChange = onRoomQueryChange,
                    onRoomClick = onRoomClick,
                    onRefresh = onRefresh,
                    onRetry = onRetry,
                )

                RoomBookingTab.MY_BOOKINGS -> MyBookingsTab(
                    uiState = uiState,
                    onStatusFilterChange = onStatusFilterChange,
                    onBookingClick = onBookingClick,
                    onRefresh = onRefresh,
                    onRetry = onRetry,
                )
            }
        }
    }

    uiState.selectedBooking?.let { booking ->
        BookingDetailBottomSheet(
            booking = booking,
            cancelling = uiState.cancelling,
            onCancel = onCancelBooking,
            onDismiss = onDismissSheet,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomsTab(
    uiState: RoomBookingListUiState,
    onQueryChange: (String) -> Unit,
    onRoomClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CoreSearchBar(
            query = uiState.roomQuery,
            onQueryChange = onQueryChange,
            placeholder = "Cari ruangan",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        PullToRefreshBox(
            isRefreshing = uiState.roomsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                uiState.roomsLoading -> LoadingBox()

                uiState.roomsShowError -> ErrorState(
                    message = uiState.roomsError ?: "Terjadi kesalahan",
                    onRetry = onRetry,
                )

                uiState.roomsEmpty -> EmptyState(
                    message = if (uiState.roomQuery.isBlank()) {
                        "Belum ada ruangan yang bisa dipinjam."
                    } else {
                        "Tidak ada ruangan yang cocok dengan pencarianmu."
                    },
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(uiState.visibleRooms, key = { it.id }) { room ->
                        RoomCard(room = room, onClick = { onRoomClick(room.id) })
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyBookingsTab(
    uiState: RoomBookingListUiState,
    onStatusFilterChange: (BookingStatus?) -> Unit,
    onBookingClick: (RoomBooking) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            statusChips.forEach { chip ->
                FilterChip(
                    selected = uiState.statusFilter == chip.status,
                    onClick = { onStatusFilterChange(chip.status) },
                    label = {
                        Text(
                            text = chip.label,
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Primary.copy(alpha = 0.12f),
                        selectedLabelColor = Primary,
                    ),
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.bookingsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                uiState.bookingsLoading -> LoadingBox()

                uiState.bookingsShowError -> ErrorState(
                    message = uiState.bookingsError ?: "Terjadi kesalahan",
                    onRetry = onRetry,
                )

                uiState.bookingsEmpty -> EmptyState(
                    message = if (uiState.statusFilter == null) {
                        "Kamu belum punya peminjaman ruangan."
                    } else {
                        "Tidak ada peminjaman dengan status ini."
                    },
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(uiState.visibleBookings, key = { it.id }) { booking ->
                        BookingCard(booking = booking, onClick = { onBookingClick(booking) })
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Primary)
    }
}

@Composable
private fun EmptyState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(text = "Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
    }
}
