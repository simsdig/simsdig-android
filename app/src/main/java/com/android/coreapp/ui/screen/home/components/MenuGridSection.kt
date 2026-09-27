package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.LocalAppColors
import com.android.core.designsystem.theme.MenuTileStrokeDark
import com.android.core.designsystem.theme.MenuTileSurfaceDark
import com.android.core.designsystem.theme.Primary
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
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import org.koin.compose.koinInject

/** Grid geometry shared across pages of the services carousel. */
private const val GRID_COLUMNS = 4
private const val GRID_ROWS = 2

/** Services per page; once the list overflows one page, it pages instead of opening a sheet. */
private const val PAGE_SIZE = GRID_COLUMNS * GRID_ROWS

/**
 * Tile geometry, shared by [ServiceTile] and the blank [EmptyServiceTile] that pads a page.
 *
 * Every number here is iOS's, read off `Core/Features/Home/Components/MenuTile.swift` rather than
 * measured off a screenshot: the mockup this was built from *is* an iOS screenshot, so the source
 * is what actually produces it. `TILE_ICON_SIZE` is iOS's `iconSize / 4` inset expressed as the
 * glyph box it leaves behind (56 - 14 - 14), and the radius is their `.radiusL`.
 */
private val TILE_SIZE = 56.dp
private val TILE_RADIUS = 16.dp
private val TILE_ICON_SIZE = 28.dp

/**
 * Layanan grid: a 4-column grid of service icons, up to two rows per page.
 *
 * When the service list overflows a single page, it splits into multiple pages the user swipes
 * through (with a dot indicator) instead of opening a "Lainnya" bottom sheet. Every page is padded
 * to a fixed 2-row height, so the grid never resizes — whether there's one page or several.
 *
 * Every service is gated on a permission the backend itself checks — never on `user.type` — so the
 * grid stays in lock-step with iOS/web and with what the API will actually serve. The exceptions are
 * Kalender and Jadwal, whose routes carry no permission at all server-side, and Kartu Pelajar,
 * which the server gates on the account type rather than on a permission (see below).
 */
@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit,
    sessionRepository: SessionRepository = koinInject()
) {
    // Kartu Pelajar is the one tile with no permission to hang on: Core answers a card request
    // from a non-student with `E-570001` regardless of what the account is granted, so the
    // account type *is* the gate here. Read from the cached session, so the tile settles
    // without waiting on /api/users/me.
    val userType by sessionRepository.getUserTypeFlow()
        .collectAsState(initial = null)
    val isStudent = UserType.fromString(userType) == UserType.STUDENT

    val allMenuItems = buildList {
        add(
            MenuItem(
                icon = R.drawable.ic_envelope_simple_fill_24,
                title = "Surat",
                iconTint = ServiceBlue,
                route = Screen.LetterList.route,
                requiredAccess = AccessCatalog.submitLetter
            )
        )
        // School calendar (holidays + events): the only ungated tile, and not by choice —
        // GET api/school-calendar enforces no route-level permission ("Returns school calendar
        // data for authenticated users"), so there is nothing to gate on. Give it a permission
        // server-side and this becomes a requiredAccess like every other tile.
        add(
            MenuItem(
                icon = R.drawable.ic_calendar_blank_fill_24,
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
                icon = R.drawable.ic_fingerprint_fill_24,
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
                icon = R.drawable.ic_trophy_fill_24,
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
                icon = R.drawable.ic_clock_fill_24,
                title = "Jadwal",
                iconTint = ServiceCyan,
                route = Screen.Jadwal.route
            )
        )
        // Extracurricular (Ekskul): gated on the derived access:extracurricular, so the one tile
        // covers the student browse list and the advisor's clubs alike.
        add(
            MenuItem(
                icon = R.drawable.ic_basketball_fill_24,
                title = "Ekskul",
                iconTint = ServiceOrange,
                route = Screen.ExtracurricularList.route,
                requiredAccess = AccessCatalog.accessExtracurricular
            )
        )
        // Room booking (Peminjaman Ruangan): gated on the create:room-booking permission
        // itself (not user.type) — matches iOS/web, and lets facility managers (who get it
        // as a derived rule off manage:facility) submit bookings too.
        add(
            MenuItem(
                // Both from iOS: the calendar-check glyph, because booking a room is an act of
                // scheduling rather than of opening a door, and the full title - "Ruangan" alone
                // is already the name of their facility-room tile, so it cannot mean this one.
                icon = R.drawable.ic_calendar_check_fill_24,
                title = "Peminjaman Ruang",
                iconTint = ServiceGreen,
                route = Screen.RoomBookingList.route,
                requiredAccess = AccessCatalog.createRoomBooking
            )
        )
        // Exam (Ujian / CBT): gated on take:exam. Students only — an admin holding `manage:all`
        // runs exams on the web but never sits one, so the wildcard must not surface this tile
        // for them; hence the literal match rather than Ability.can.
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
        // Kartu Pelajar: student-only, and by account type rather than permission — see above.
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
        // Class roster admin (Kelola Kelas / Rombel): gated on manage:class.
        add(
            MenuItem(
                icon = R.drawable.ic_users_three_fill_24,
                title = "Rombel",
                iconTint = ServiceTeal,
                route = Screen.ClassRosterList.route,
                requiredAccess = AccessCatalog.manageClass
            )
        )
        // Direktori Pengguna (AND-72): three separate tiles rather than one, because the three
        // populations are three independent permissions server-side — an operator who only holds
        // `manage:student` must see Siswa alone, not a combined directory they're half locked out
        // of. All three land on the same :feature:directory list screen, parameterised by kind.
        add(
            MenuItem(
                icon = R.drawable.ic_student_fill_24,
                title = "Siswa",
                iconTint = ServiceBlue,
                route = Screen.StudentDirectory.route,
                requiredAccess = AccessCatalog.manageStudent
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_chalkboard_teacher_fill_24,
                title = "Guru",
                iconTint = ServiceBrown,
                route = Screen.TeacherDirectory.route,
                requiredAccess = AccessCatalog.manageTeacher
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_identification_badge_fill_24,
                title = "Tendik",
                iconTint = ServiceIndigo,
                route = Screen.StaffDirectory.route,
                requiredAccess = AccessCatalog.manageStaff
            )
        )
    }

    val ability by sessionRepository.getAbilityFlow()
        .collectAsState(initial = Ability.EMPTY)

    val menuItems = remember(ability, isStudent) {
        allMenuItems.filter { item ->
            val required = item.requiredAccess ?: return@filter true
            if (item.exactAccess) ability.canExactly(required) else ability.can(required)
        }
    }

    val onItemClick: (MenuItem) -> Unit = { item ->
        if (item.route.isNotEmpty()) onMenuClick(item) else onFeatureComingSoon()
    }

    // Once the services overflow one page, split into PAGE_SIZE-sized pages the user swipes
    // through. Every page — including a lone first page with few items — is padded to a full
    // page so the grid's height stays fixed regardless of item count or page count.
    val pages = remember(menuItems) {
        menuItems.chunked(PAGE_SIZE).map { page -> page + List(PAGE_SIZE - page.size) { null } }
    }

    val pagerState = rememberPagerState { pages.size }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(state = pagerState, verticalAlignment = Alignment.Top) { page ->
            ServiceGrid(
                items = pages[page],
                onServiceClick = onItemClick,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (pages.size > 1) {
            Spacer(modifier = Modifier.height(16.dp))
            PageIndicator(
                pageCount = pages.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Renders [items] as a static grid of [GRID_COLUMNS] equal-width columns; `null` pads empty cells. */
@Composable
private fun ServiceGrid(
    items: List<MenuItem?>,
    onServiceClick: (MenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemSpacing = 12.dp
    val rowSpacing = 16.dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        items.chunked(GRID_COLUMNS).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                rowItems.forEach { item ->
                    if (item != null) {
                        ServiceTile(
                            icon = item.icon,
                            title = item.title,
                            tint = item.iconTint,
                            onClick = { onServiceClick(item) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        // A same-sized blank tile, not a bare Spacer — an all-padding row must
                        // still claim a real tile's height, or it collapses to 0 and the page
                        // ends up shorter than the others (icons drift to mid-pager instead of
                        // sitting at the top).
                        EmptyServiceTile(modifier = Modifier.weight(1f))
                    }
                }
                // Pad the final row so the remaining columns keep their width.
                repeat(GRID_COLUMNS - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Dot indicator for the services pager: the active dot stretches into a pill. */
@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val isActive = index == currentPage
            val width by animateDpAsState(if (isActive) 20.dp else 6.dp, label = "dotWidth")
            val color by animateColorAsState(if (isActive) Primary else DividerLight, label = "dotColor")
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(width)
                    .background(color = color, shape = CircleShape)
            )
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
        val isDark = LocalAppColors.current === DarkAppColors
        val tileShape = RoundedCornerShape(TILE_RADIUS)

        Box(
            modifier = Modifier
                .size(TILE_SIZE)
                // No shadow, matching iOS, which draws the plate as a flat card surface. Dark is
                // the one place Android has to add something of its own: our body is a
                // #161B22 -> #0D1117 gradient, so a #1C2128 card dissolves into it and leaves a
                // floating icon. A lighter surface and a hairline stroke carry it instead.
                .then(
                    if (isDark) Modifier.border(1.dp, MenuTileStrokeDark, tileShape)
                    else Modifier
                )
                .background(
                    color = if (isDark) MenuTileSurfaceDark else BackgroundPaperLight,
                    shape = tileShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(TILE_ICON_SIZE)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
            // Two reserved lines, as iOS does. Not a formatting preference: they tried one line
            // first and it clipped the leading glyph off long titles, because a centred single
            // line scaled wider than its cell overflows the clip on both sides. Wrapping removes
            // the overflow, and it keeps every tile the same height whatever the title.
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Blank stand-in for a padded grid cell — same icon-box + label footprint as [ServiceTile] so a
 * row of only padding cells still claims a real row's height instead of collapsing to 0.
 */
@Composable
private fun EmptyServiceTile(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.size(TILE_SIZE))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            minLines = 2,
            maxLines = 2
        )
    }
}
