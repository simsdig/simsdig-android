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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.adaptiveColumns
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.roombooking.domain.model.BookingDisplayStatus
import com.android.feature.roombooking.domain.model.BookingStatus
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.model.RoomType
import com.android.feature.roombooking.ui.components.BookingCard
import com.android.feature.roombooking.ui.components.BookingDetailBottomSheet
import com.android.feature.roombooking.ui.components.RoomCard
import java.time.LocalDateTime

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
    // A room card is a photo tile, not a text row: stretched across a tablet its 16:9 cover becomes
    // a 700dp-tall band. The catalogue therefore gains columns with the window (1 / 2 / 3) instead
    // of being capped to one narrow strip - the only place in these two modules where the layout
    // genuinely changes shape rather than just narrowing.
    val roomColumns = adaptiveColumns(compact = 1, medium = 2, expanded = 3)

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

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(roomColumns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    gridItems(uiState.visibleRooms, key = { it.id }) { room ->
                        RoomCard(room = room, onClick = { onRoomClick(room.id) })
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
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
        // Bounded so the chips sit over the cards below them instead of trailing off to the left of
        // an empty half-window. The cap goes before the scroller, not after: a horizontal scroller
        // offers its child an unbounded width, and contentWidth is a no-op against that. The 20dp
        // padding stays inside the scroller so it still scrolls away as it does today.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .contentWidth()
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

                // A chronological list of text summaries, so it stays one column and is bounded
                // per row - not a grid like the room catalogue next door.
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // fillMaxWidth first: contentWidth centres its child at the width the child
                    // measured, so a card that did not fill would float mid-window.
                    items(uiState.visibleBookings, key = { it.id }) { booking ->
                        BookingCard(
                            booking = booking,
                            onClick = { onBookingClick(booking) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentWidth(),
                        )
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
            .contentWidth()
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
            .contentWidth()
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

private val previewRooms = listOf(
    Room(
        id = "r1",
        name = "Laboratorium Komputer 1",
        type = RoomType.LABORATORY,
        code = "LAB-01",
        floor = 2,
        capacity = 36,
        imageUrl = null,
        buildingName = "Gedung A",
        locationName = "Sayap Utara",
    ),
    Room(
        id = "r2",
        name = "Aula Serbaguna",
        type = RoomType.SUPPORTING_ROOM,
        code = "AULA",
        floor = 1,
        capacity = 200,
        imageUrl = null,
        buildingName = "Gedung B",
        locationName = null,
    ),
    Room(
        id = "r3",
        name = "Perpustakaan",
        type = RoomType.LIBRARY,
        code = "PERPUS",
        floor = 1,
        capacity = 60,
        imageUrl = null,
        buildingName = "Gedung C",
        locationName = null,
    ),
    Room(
        id = "r4",
        name = "Ruang Rapat Guru",
        type = RoomType.PRINCIPAL_TEACHER_ROOM,
        code = "RPT-01",
        floor = 2,
        capacity = 20,
        imageUrl = null,
        buildingName = "Gedung A",
        locationName = null,
    ),
)

private val previewBookings = listOf(
    RoomBooking(
        id = "b1",
        roomId = "r1",
        roomName = "Laboratorium Komputer 1",
        purpose = "Pelatihan olimpiade informatika untuk kelas XI dan XII",
        startAt = LocalDateTime.of(2026, 8, 12, 9, 0),
        endAt = LocalDateTime.of(2026, 8, 12, 11, 0),
        status = BookingStatus.PENDING,
        displayStatus = BookingDisplayStatus.PENDING,
        reviewNote = null,
        requestedByName = "Pak Hendra",
    ),
    RoomBooking(
        id = "b2",
        roomId = "r2",
        roomName = "Aula Serbaguna",
        purpose = "Rapat wali kelas",
        startAt = LocalDateTime.of(2026, 8, 14, 13, 0),
        endAt = LocalDateTime.of(2026, 8, 14, 15, 0),
        status = BookingStatus.APPROVED,
        displayStatus = BookingDisplayStatus.APPROVED,
        reviewNote = "Disetujui, siapkan proyektor sendiri.",
        requestedByName = "Bu Rina",
    ),
)

@AdaptivePreviews
@Composable
private fun RoomBookingListRoomsPreview() {
    CoreAppTheme(darkTheme = false) {
        RoomBookingListContent(
            uiState = RoomBookingListUiState(
                selectedTab = RoomBookingTab.ROOMS,
                rooms = previewRooms,
            ),
            onTabSelected = {},
            onRoomQueryChange = {},
            onStatusFilterChange = {},
            onRoomClick = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
            onBookingClick = {},
            onDismissSheet = {},
            onCancelBooking = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun RoomBookingListMyBookingsPreview() {
    CoreAppTheme(darkTheme = false) {
        RoomBookingListContent(
            uiState = RoomBookingListUiState(
                selectedTab = RoomBookingTab.MY_BOOKINGS,
                bookings = previewBookings,
            ),
            onTabSelected = {},
            onRoomQueryChange = {},
            onStatusFilterChange = {},
            onRoomClick = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
            onBookingClick = {},
            onDismissSheet = {},
            onCancelBooking = {},
        )
    }
}
