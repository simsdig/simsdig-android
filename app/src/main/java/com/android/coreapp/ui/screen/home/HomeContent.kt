package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.Spacing
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.components.AgendaRead
import com.android.coreapp.ui.screen.home.components.AnnouncementSection
import com.android.coreapp.ui.screen.home.components.HeaderCollapseRange
import com.android.coreapp.ui.screen.home.components.HomeTopBar
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.TodayAttendanceCard
import com.android.coreapp.ui.screen.home.components.greetings
import com.android.coreapp.ui.screen.home.components.hasOwnLessons
import com.android.coreapp.ui.screen.home.components.headerCollapseFraction
import com.android.coreapp.ui.screen.home.components.rememberSchoolNow
import com.android.coreapp.ui.screen.home.components.schoolZone
import com.android.coreapp.ui.screen.home.components.todayAgenda
import java.time.LocalDate

/**
 * Beranda, as the Figma page Home draws it (frames "Awal", "Digulir", "Sudah presensi masuk" and
 * their dark twins): a header that collapses as the content scrolls under it, the "Card / Hari
 * ini", the "Layanan Utama" tiles and the latest "Pengumuman", on bg/body.
 *
 * The bottom navigation and its raised Scan button belong to the host (`MainLayout`), which pads
 * this screen by the bar's height; the Scan button rises over the end of the content, which the
 * 24dp at the bottom leaves room for.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    // The bell is not part of HomeUiState: the count belongs to NotificationViewModel, which Beranda
    // keeps alive purely to paint this badge. Tapping the bell opens the Notifikasi screen.
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    /** The services this user may open, already filtered by permission (rememberHomeServices). */
    services: List<MenuItem>,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    /** A fixed date and minute of day for previews; the school zone's "now" otherwise. */
    previewNow: Pair<LocalDate, Int>? = null
) {
    val collapseRangePx = with(LocalDensity.current) { HeaderCollapseRange.toPx() }
    val collapseFraction = remember(scrollState, collapseRangePx) {
        derivedStateOf { headerCollapseFraction(scrollState.value, collapseRangePx) }
    }
    // One clock for the header's greeting and the card's date and agenda, in the school's zone,
    // kept current across resumes (see rememberSchoolNow).
    val zoneId = remember(uiState.attendanceTimeZone) { schoolZone(uiState.attendanceTimeZone) }
    val now = previewNow ?: rememberSchoolNow(zoneId)
    val greeting = greetings(hour = now.second / 60)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        // Drawn above the content, so its shadow falls on what scrolls beneath it.
        HomeTopBar(
            userName = uiState.userName,
            userProfile = uiState.userProfile,
            greeting = greeting,
            onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
            unreadCount = unreadCount,
            onNotificationClick = onNotificationClick,
            collapseFraction = { collapseFraction.value },
            modifier = Modifier.zIndex(1f)
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onEvent(HomeEvent.Refresh) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // Figma "Block / Hari ini": 8dp under the header, 16dp in from the edges.
                TodayAttendanceCard(
                    attendance = uiState.todayAttendance,
                    timeZone = uiState.attendanceTimeZone,
                    isAttendanceLoading = uiState.isAttendanceLoading,
                    // Gated on the permission its destination needs, as the Presensi tile is.
                    showAttendance = uiState.canSubmitAttendance,
                    agenda = todayAgenda(
                        // Only a student's class or a teacher's own periods are this reader's
                        // lessons; any other account would be shown the whole school's.
                        lessons = if (hasOwnLessons(uiState.userType)) {
                            AgendaRead(
                                items = uiState.todaySchedule,
                                isLoading = uiState.isScheduleLoading,
                                failed = uiState.isScheduleFailed
                            )
                        } else {
                            AgendaRead.none()
                        },
                        events = AgendaRead(
                            items = uiState.todayEvents,
                            isLoading = uiState.isEventsLoading,
                            failed = uiState.isEventsFailed
                        ),
                        holiday = uiState.todayHoliday,
                        today = now.first,
                        nowMinutes = now.second
                    ),
                    queuedCheckIn = uiState.queuedCheckIn,
                    queuedCheckOut = uiState.queuedCheckOut,
                    onAttendanceClick = { onEvent(HomeEvent.OnMenuClick(Screen.Attendance.route)) },
                    onAgendaClick = { onEvent(HomeEvent.OnMenuClick(Screen.Jadwal.route)) },
                    now = now,
                    modifier = Modifier.padding(
                        start = Spacing.md,
                        end = Spacing.md,
                        top = Spacing.xs
                    )
                )

                MenuGridSection(
                    services = services,
                    onMenuClick = { menuItem -> onEvent(HomeEvent.OnMenuClick(menuItem.route)) },
                    onFeatureComingSoon = { onEvent(HomeEvent.OnFeatureComingSoon) }
                )

                AnnouncementSection(
                    announcements = uiState.announcements,
                    isLoading = uiState.isAnnouncementsLoading,
                    onSeeAll = { onEvent(HomeEvent.OnSeeAllAnnouncements) },
                    onAnnouncementClick = { slug -> onEvent(HomeEvent.OnAnnouncementClick(slug)) },
                    modifier = Modifier.padding(bottom = Spacing.xl)
                )
            }
        }
    }
}
