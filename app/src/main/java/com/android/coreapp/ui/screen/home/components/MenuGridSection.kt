package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.MenuItem
import com.android.core.common.access.Ability
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.model.UserType
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.BackgroundPaperLight
import org.koin.compose.koinInject

/** Grid geometry shared by the home grid and the "Semua Layanan" sheet. */
private const val GRID_COLUMNS = 4

/**
 * When the visible services (including the trailing "Lainnya" tile) would exceed this many cells,
 * the home grid collapses to the first [MAX_VISIBLE_CELLS] - 1 services + "Lainnya"; the full list
 * then lives in the bottom sheet.
 */
private const val MAX_VISIBLE_CELLS = GRID_COLUMNS * 2

/**
 * Layanan grid: a static 4-column grid of service icons (up to two rows on the home screen).
 *
 * The last cell is a "Lainnya" tile whenever the full service list doesn't fit; tapping it opens a
 * [ModalBottomSheet] listing every service. Services are filtered by [userType] and the user's
 * permissions before anything is shown.
 */
@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit,
    userType: UserType = UserType.GENERAL,
    sessionRepository: SessionRepository = koinInject()
) {
    val allMenuItems = buildList {
        add(
            MenuItem(
                icon = R.drawable.ic_envelope_simple_fill_24,
                title = "Surat",
                backgroundColor = Info,
                route = Screen.LetterList.route,
                requiredAccess = AccessCatalog.submitLetter
            )
        )
        // School calendar (holidays + events): visible to every signed-in user.
        add(
            MenuItem(
                icon = R.drawable.ic_calendar_blank_fill_24,
                title = "Kalender",
                backgroundColor = Primary,
                route = Screen.Calendar.route
            )
        )
        // Attendance (presensi): gated on submit:attendance (self clock-in/out).
        add(
            MenuItem(
                icon = R.drawable.ic_qr,
                title = "Presensi",
                backgroundColor = Success,
                route = Screen.Attendance.route,
                requiredAccess = AccessCatalog.submitAttendance
            )
        )
        if (userType != UserType.GENERAL) {
            add(
                MenuItem(
                    icon = R.drawable.ic_trophy_fill_24,
                    title = "Prestasi",
                    backgroundColor = Warning,
                    route = Screen.AchievementList.route
                )
            )
            // Class timetable (Jadwal Pelajaran): read:schedule was retired outright in CR-553
            // (the route is authenticated-only now), so this is gated on user type alone.
            add(
                MenuItem(
                    icon = R.drawable.ic_clock_fill_24,
                    title = "Jadwal",
                    backgroundColor = Secondary,
                    route = Screen.Jadwal.route
                )
            )
        }
        if (userType == UserType.STUDENT) {
            add(
                MenuItem(
                    icon = R.drawable.ic_basketball_fill_24,
                    title = "Ekskul",
                    backgroundColor = TextPrimaryLight,
                    route = Screen.ExtracurricularList.route
                )
            )
        }
        // Room booking (Peminjaman Ruangan): gated on the create:room-booking permission
        // itself (not user.type) — matches iOS/web, and lets facility managers (who get it
        // as a derived rule off manage:facility) submit bookings too.
        add(
            MenuItem(
                icon = R.drawable.ic_door_open_fill_24,
                title = "Peminjaman Ruangan",
                backgroundColor = Secondary,
                route = Screen.RoomBookingList.route,
                requiredAccess = AccessCatalog.createRoomBooking
            )
        )
        // Exam (Ujian / CBT): gated on take:exam, granted to students only.
        add(
            MenuItem(
                icon = R.drawable.ic_exam_24,
                title = "Ujian",
                backgroundColor = Error,
                route = Screen.ExamList.route,
                requiredAccess = AccessCatalog.takeExam
            )
        )
        // Class roster admin (Kelola Kelas / Rombel): gated on manage:class.
        add(
            MenuItem(
                icon = R.drawable.ic_chalkboard_teacher_fill_24,
                title = "Kelola Kelas",
                backgroundColor = Info,
                route = Screen.ClassRosterList.route,
                requiredAccess = AccessCatalog.manageClass
            )
        )
    }

    val ability by sessionRepository.getAbilityFlow()
        .collectAsState(initial = Ability.EMPTY)

    val menuItems = remember(ability, userType) {
        allMenuItems.filter { item ->
            val required = item.requiredAccess
            required == null || ability.can(required)
        }
    }

    var showAllServices by remember { mutableStateOf(false) }

    val onItemClick: (MenuItem) -> Unit = { item ->
        if (item.route.isNotEmpty()) onMenuClick(item) else onFeatureComingSoon()
    }

    // The home grid always ends with a "Lainnya" tile that opens the full list, so it shows at most
    // MAX_VISIBLE_CELLS - 1 services; any remainder lives only in the sheet.
    val primaryItems = menuItems.take(MAX_VISIBLE_CELLS - 1)

    val cells = buildList<ServiceCell> {
        primaryItems.forEach { add(ServiceCell.Service(it)) }
        add(ServiceCell.More)
    }

    ServiceGrid(
        cells = cells,
        onServiceClick = onItemClick,
        onMoreClick = { showAllServices = true },
        modifier = modifier.fillMaxWidth()
    )

    if (showAllServices) {
        AllServicesSheet(
            items = menuItems,
            onItemClick = { item ->
                showAllServices = false
                onItemClick(item)
            },
            onDismiss = { showAllServices = false }
        )
    }
}

/** A single slot in the services grid: either a real service or the trailing "Lainnya" opener. */
private sealed interface ServiceCell {
    data class Service(val item: MenuItem) : ServiceCell
    data object More : ServiceCell
}

/** Renders [cells] as a static grid of [GRID_COLUMNS] equal-width columns, wrapping into rows. */
@Composable
private fun ServiceGrid(
    cells: List<ServiceCell>,
    onServiceClick: (MenuItem) -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemSpacing = 12.dp
    val rowSpacing = 16.dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        cells.chunked(GRID_COLUMNS).forEach { rowCells ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                rowCells.forEach { cell ->
                    when (cell) {
                        is ServiceCell.Service -> ServiceTile(
                            icon = cell.item.icon,
                            title = cell.item.title,
                            tint = cell.item.backgroundColor,
                            onClick = { onServiceClick(cell.item) },
                            modifier = Modifier.weight(1f)
                        )

                        ServiceCell.More -> ServiceTile(
                            icon = R.drawable.ic_squares_four_fill_24,
                            title = "Lainnya",
                            tint = Primary,
                            onClick = onMoreClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                // Pad the final row so the remaining columns keep their width.
                repeat(GRID_COLUMNS - rowCells.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Bottom sheet listing every available service in the same grid layout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllServicesSheet(
    items: List<MenuItem>,
    onItemClick: (MenuItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "Semua Layanan",
                fontFamily = CustomFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Pilih layanan yang ingin kamu buka",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                color = TextSecondaryLight
            )

            Spacer(modifier = Modifier.height(20.dp))

            ServiceGrid(
                cells = items.map { ServiceCell.Service(it) },
                onServiceClick = onItemClick,
                onMoreClick = {},
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ServiceTile(
    icon: Int,
    title: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    // Card surface: white in light, dark elevated surface (#1C2128) in dark.
                    color = BackgroundPaperLight,
                    shape = RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
