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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.coreapp.R
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.MenuItem
import com.android.core.common.access.Ability
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.model.UserType
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.ServiceBlue
import com.android.core.designsystem.theme.ServiceBrown
import com.android.core.designsystem.theme.ServiceCyan
import com.android.core.designsystem.theme.ServiceGreen
import com.android.core.designsystem.theme.ServiceIndigo
import com.android.core.designsystem.theme.ServiceOrange
import com.android.core.designsystem.theme.ServicePink
import com.android.core.designsystem.theme.ServiceRed
import com.android.core.designsystem.theme.ServiceTeal
import com.android.core.designsystem.theme.ServiceYellow
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.shadowLightXs
import org.koin.compose.koinInject
import com.android.feature.attendance.R as AttendanceR

/** Grid geometry of the Figma "Block / Layanan": four tiles a row, 12dp apart, rows 16dp apart. */
private const val GRID_COLUMNS = 4

/** How many tiles Beranda itself shows (Figma "Layanan Utama": two rows of four). */
internal const val PRIMARY_SERVICE_COUNT = 8

/** Figma "Tile / Layanan" 264:3: a 56dp plate holding a 24dp icon. */
private val TILE_PLATE_SIZE = 56.dp
private val TILE_ICON_SIZE = 24.dp

/**
 * Every Beranda service in display order, before the permission filter.
 *
 * The first [PRIMARY_SERVICE_COUNT] are the eight tiles of the Figma "Layanan Utama" (Surat,
 * Kalender, Presensi, Prestasi, Jadwal, Ekskul, Peminjaman Ruang, Rombel), in the frame's order.
 * Ujian, Kartu Pelajar, Siswa, Guru and Tendik follow: the redesign has no tile for them, so they
 * show on Beranda only when a user lacks one of the eight, and always in the "Lihat semua" sheet.
 * None of them is dropped.
 *
 * Every service is gated on a permission the backend itself checks — never on `user.type` — so the
 * grid stays in lock-step with iOS/web and with what the API will actually serve. The exceptions are
 * Kalender and Jadwal, whose routes carry no permission at all server-side, and Kartu Pelajar,
 * which the server gates on the account type rather than on a permission (see below).
 *
 * Icons are Phosphor regular, tinted with the service colour (identity, not status). Surat moved to
 * indigo in the redesign so it no longer reads as a second Presensi.
 */
internal fun homeServices(isStudent: Boolean): List<MenuItem> = buildList {
    add(
        MenuItem(
            icon = R.drawable.ic_ph_envelope,
            title = "Surat",
            iconTint = ServiceIndigo,
            route = Screen.LetterList.route,
            requiredAccess = AccessCatalog.submitLetter
        )
    )
    // School calendar (Libur + Kegiatan): ungated by design — everybody signed in reads the whole
    // calendar (KB SG-A-17 rule 10), so GET api/calendar/entries checks no permission. Only adding,
    // changing and deleting need manage:school-calendar, which the calendar screen gates itself.
    add(
        MenuItem(
            icon = AttendanceR.drawable.ic_ph_calendar_blank,
            title = "Kalender",
            iconTint = ServicePink,
            route = Screen.Calendar.route
        )
    )
    // Attendance (presensi): gated on the literal submit:attendance (self clock-in/out). KB
    // SG-A-12's Pelaku table keeps manage:attendance and manage:all out of it on purpose — an
    // admin runs attendance on the web without owing any themselves — so the wildcard that
    // Ability.can honours must not open this tile.
    add(
        MenuItem(
            // Fingerprint, not the QR glyph: QR stopped being the only way to check in,
            // and the QR mark is already spoken for as its own action in the bottom bar.
            icon = R.drawable.ic_ph_fingerprint,
            title = "Presensi",
            iconTint = ServiceBlue,
            route = Screen.Attendance.route,
            requiredAccess = AccessCatalog.submitAttendance,
            exactAccess = true
        )
    )
    // Achievements (Prestasi): gated on the derived access:achievement — the backend admits
    // either submit:achievement or verify:achievement on GET/POST /api/achievements.
    add(
        MenuItem(
            icon = R.drawable.ic_ph_trophy,
            title = "Prestasi",
            iconTint = ServiceYellow,
            route = Screen.AchievementList.route,
            requiredAccess = AccessCatalog.accessAchievement
        )
    )
    // Class timetable (Jadwal Pelajaran): ungated like Kalender, and for the same reason —
    // GET /api/schedules is an authenticated read with no ability gate, and the old
    // `read:schedule` permission was pruned from every role server-side.
    add(
        MenuItem(
            icon = R.drawable.ic_ph_clock,
            title = "Jadwal",
            iconTint = ServiceCyan,
            route = Screen.Jadwal.route
        )
    )
    // Extracurricular (Ekskul): gated on the derived access:extracurricular, so the one tile
    // covers the student browse list and the advisor's clubs alike.
    add(
        MenuItem(
            icon = R.drawable.ic_ph_basketball,
            title = "Ekskul",
            iconTint = ServiceOrange,
            route = Screen.ExtracurricularList.route,
            requiredAccess = AccessCatalog.accessExtracurricular
        )
    )
    // Room booking (Peminjaman Ruangan): gated on the create:room-booking permission itself (not
    // user.type) — matches iOS/web, and lets facility managers (who get it as a derived rule off
    // manage:facility) submit bookings too.
    add(
        MenuItem(
            // Both from iOS: the calendar-check glyph, because booking a room is an act of
            // scheduling rather than of opening a door, and the full title - "Ruangan" alone
            // is already the name of their facility-room tile, so it cannot mean this one.
            icon = R.drawable.ic_ph_calendar_check,
            title = "Peminjaman Ruang",
            iconTint = ServiceGreen,
            route = Screen.RoomBookingList.route,
            requiredAccess = AccessCatalog.createRoomBooking
        )
    )
    // Class roster admin (Kelola Kelas / Rombel): gated on manage:class.
    add(
        MenuItem(
            icon = R.drawable.ic_ph_users_three,
            title = "Rombel",
            iconTint = ServiceTeal,
            route = Screen.ClassRosterList.route,
            requiredAccess = AccessCatalog.manageClass
        )
    )
    // ---- Beyond the eight Figma tiles: reachable from "Lihat semua" ----
    // Exam (Ujian / CBT): gated on take:exam. Students only — an admin holding `manage:all` runs
    // exams on the web but never sits one, so the wildcard must not surface this tile for them;
    // hence the literal match rather than Ability.can.
    add(
        MenuItem(
            icon = R.drawable.ic_exam_24,
            title = "Ujian",
            iconTint = ServiceRed,
            route = Screen.ExamList.route,
            requiredAccess = AccessCatalog.takeExam,
            exactAccess = true
        )
    )
    // Kartu Pelajar is the one tile with no permission to hang on: Core answers a card request
    // from a non-student with `E-570001` regardless of what the account is granted, so the
    // account type *is* the gate here.
    if (isStudent) {
        add(
            MenuItem(
                icon = R.drawable.ic_card_24,
                title = "Kartu Pelajar",
                iconTint = ServiceTeal,
                route = Screen.StudentCard.route
            )
        )
    }
    // Direktori Pengguna (AND-72): three separate tiles rather than one, because the three
    // populations are three independent permissions server-side — an operator who only holds
    // `manage:student` must see Siswa alone, not a combined directory they're half locked out
    // of. All three land on the same :feature:directory list screen, parameterised by kind.
    add(
        MenuItem(
            icon = R.drawable.ic_ph_student,
            title = "Siswa",
            iconTint = ServiceBlue,
            route = Screen.StudentDirectory.route,
            requiredAccess = AccessCatalog.manageStudent
        )
    )
    add(
        MenuItem(
            icon = R.drawable.ic_chalkboard_teacher_24,
            title = "Guru",
            iconTint = ServiceBrown,
            route = Screen.TeacherDirectory.route,
            requiredAccess = AccessCatalog.manageTeacher
        )
    )
    add(
        MenuItem(
            icon = R.drawable.ic_ph_identification_badge,
            title = "Tendik",
            iconTint = ServiceIndigo,
            route = Screen.StaffDirectory.route,
            requiredAccess = AccessCatalog.manageStaff
        )
    )
}

/** The services [ability] may open, in display order. */
internal fun List<MenuItem>.permittedBy(ability: Ability): List<MenuItem> = filter { item ->
    val required = item.requiredAccess ?: return@filter true
    if (item.exactAccess) ability.canExactly(required) else ability.can(required)
}

/**
 * The signed-in user's services, kept in step with the permission list (refreshed on every Beranda
 * visit) and the cached account type, so a grant revoked on the web disappears without a re-login.
 */
@Composable
fun rememberHomeServices(sessionRepository: SessionRepository = koinInject()): List<MenuItem> {
    // Read from the cached session, so the Kartu Pelajar tile settles without waiting on
    // /api/users/me.
    val userType by sessionRepository.getUserTypeFlow().collectAsState(initial = null)
    val ability by sessionRepository.getAbilityFlow().collectAsState(initial = Ability.EMPTY)
    val isStudent = UserType.fromString(userType) == UserType.STUDENT
    return remember(ability, isStudent) { homeServices(isStudent).permittedBy(ability) }
}

/**
 * Figma "Layanan Utama": the section header with "Lihat semua" over two rows of four
 * [ServiceTile]s. Beranda shows the first [PRIMARY_SERVICE_COUNT] of [services]; "Lihat semua"
 * opens a sheet with every one of them, so the services beyond the eight are still a tap away.
 *
 * [services] is already filtered by permission (see [rememberHomeServices]), so every tile here
 * opens a screen its user may use.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuGridSection(
    services: List<MenuItem>,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAll by rememberSaveable { mutableStateOf(false) }

    val onItemClick: (MenuItem) -> Unit = { item ->
        if (item.route.isNotEmpty()) onMenuClick(item) else onFeatureComingSoon()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Layanan Utama",
            actionText = "Lihat semua",
            onActionClick = { showAll = true }
        )
        ServiceGrid(
            items = services.take(PRIMARY_SERVICE_COUNT),
            onServiceClick = onItemClick,
            modifier = Modifier.padding(horizontal = Spacing.md)
        )
    }

    if (showAll) {
        ModalBottomSheet(
            onDismissRequest = { showAll = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
            containerColor = BackgroundBodySolid
        ) {
            AllServicesContent(
                services = services,
                onServiceClick = { item ->
                    showAll = false
                    onItemClick(item)
                }
            )
        }
    }
}

/** The "Lihat semua" sheet: every service the user may open, in the same tiles as Beranda. */
@Composable
internal fun AllServicesContent(
    services: List<MenuItem>,
    onServiceClick: (MenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = Spacing.xl)
    ) {
        Text(
            text = "Semua Layanan",
            modifier = Modifier.padding(horizontal = Spacing.md),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight
        )
        Spacer(modifier = Modifier.size(Spacing.md))
        ServiceGrid(
            items = services,
            onServiceClick = onServiceClick,
            modifier = Modifier.padding(horizontal = Spacing.md)
        )
    }
}

/** [items] in rows of [GRID_COLUMNS] equal-width columns; a short last row keeps the column width. */
@Composable
private fun ServiceGrid(
    items: List<MenuItem>,
    onServiceClick: (MenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        items.chunked(GRID_COLUMNS).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.Top
            ) {
                rowItems.forEach { item ->
                    ServiceTile(
                        item = item,
                        onClick = { onServiceClick(item) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(GRID_COLUMNS - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Figma "Tile / Layanan" 264:3: a 56dp bg/surface plate at radius lg with Shadow/Light/xs, the
 * Phosphor icon 24dp in the service colour, and the label in Label/Medium text/primary centred
 * under it. The label wraps instead of clipping, so a long title or a large font grows the tile
 * downward rather than cutting letters off.
 */
@Composable
private fun ServiceTile(
    item: MenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plateShape = RoundedCornerShape(BorderRadius.lg)
    Column(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onClick
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(TILE_PLATE_SIZE)
                .shadowLightXs(plateShape)
                .background(color = BackgroundPaperLight, shape = plateShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(item.icon),
                // The label below already names the tile.
                contentDescription = null,
                tint = item.iconTint,
                modifier = Modifier.size(TILE_ICON_SIZE)
            )
        }

        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
