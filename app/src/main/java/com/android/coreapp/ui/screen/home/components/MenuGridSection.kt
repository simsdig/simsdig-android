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
import com.android.feature.letter.navigation.LetterRoutes
import org.koin.compose.koinInject

private const val GRID_COLUMNS = 4
private const val GRID_ROWS = 2

private const val PAGE_SIZE = GRID_COLUMNS * GRID_ROWS

private val TILE_SIZE = 56.dp
private val TILE_RADIUS = 16.dp
private val TILE_ICON_SIZE = 28.dp

@Composable
fun MenuGridSection(
    modifier: Modifier = Modifier,
    onMenuClick: (MenuItem) -> Unit,
    onFeatureComingSoon: () -> Unit,
    sessionRepository: SessionRepository = koinInject()
) {
    // Kartu Pelajar has no permission: Core answers non-students with E-570001, so the account type is the gate.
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
        // No permission names a disposition holder: the principal and coordinator are positions, and any
        // staff member may be handed one, so everyone but a student gets the inbox (as on the web). Held back until the
        // user type is known so a student never sees the tile flash in.
        if (userType != null && !isStudent) {
            add(
                MenuItem(
                    icon = R.drawable.ic_file_text_fill_24,
                    title = "Disposisi",
                    iconTint = ServiceIndigo,
                    route = LetterRoutes.DISPOSITION_INBOX
                )
            )
        }
        add(
            MenuItem(
                icon = R.drawable.ic_calendar_blank_fill_24,
                title = "Kalender",
                iconTint = ServicePink,
                route = Screen.Calendar.route
            )
        )
        // Literal submit:attendance: manage:attendance and manage:all must not open this tile (KB SG-A-12).
        add(
            MenuItem(
                icon = R.drawable.ic_fingerprint_fill_24,
                title = "Presensi",
                iconTint = ServiceBlue,
                route = Screen.Attendance.route,
                requiredAccess = AccessCatalog.submitAttendance,
                exactAccess = true
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_trophy_fill_24,
                title = "Prestasi",
                iconTint = ServiceYellow,
                route = Screen.AchievementList.route,
                requiredAccess = AccessCatalog.accessAchievement
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_clock_fill_24,
                title = "Jadwal",
                iconTint = ServiceCyan,
                route = Screen.Jadwal.route
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_basketball_fill_24,
                title = "Ekskul",
                iconTint = ServiceOrange,
                route = Screen.ExtracurricularList.route,
                requiredAccess = AccessCatalog.accessExtracurricular
            )
        )
        add(
            MenuItem(
                icon = R.drawable.ic_calendar_check_fill_24,
                title = "Peminjaman Ruang",
                iconTint = ServiceGreen,
                route = Screen.RoomBookingList.route,
                requiredAccess = AccessCatalog.createRoomBooking
            )
        )
        // Literal take:exam: an admin with `manage:all` never sits an exam, so the wildcard must not show the tile.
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
        add(
            MenuItem(
                icon = R.drawable.ic_users_three_fill_24,
                title = "Rombel",
                iconTint = ServiceTeal,
                route = Screen.ClassRosterList.route,
                requiredAccess = AccessCatalog.manageClass
            )
        )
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
                        // A blank tile of real height, not a Spacer: an all-padding row would collapse and shorten the page.
                        EmptyServiceTile(modifier = Modifier.weight(1f))
                    }
                }
                repeat(GRID_COLUMNS - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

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
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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
