package com.android.coreapp.ui.screen.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.android.coreapp.ui.screen.home.components.AnnouncementSection
import com.android.coreapp.ui.screen.home.components.HomeLeafOverlay
import com.android.coreapp.ui.screen.home.components.HomeSkyBackdrop
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.SchedulePreviewCard
import com.android.coreapp.ui.screen.home.components.SectionHeader
import com.android.coreapp.ui.screen.home.components.StickyBarHome
import com.android.coreapp.ui.screen.home.components.TodayAttendanceCard
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.SkyGradientBottom
import com.android.core.designsystem.theme.SkyGradientTop
import com.android.feature.violation.ui.components.OwnViolationPointsCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    val triggerPx = with(LocalDensity.current) { 100.dp.toPx() }
    val showStickyBar by remember {
        derivedStateOf { scrollState.value > triggerPx }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0.dp),
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onEvent(HomeEvent.Refresh) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(BackgroundDefaultLight)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(scrollState)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    HomeSkyBackdrop(modifier = Modifier.matchParentSize())

                    Column(modifier = Modifier.padding(top = 4.dp, bottom = 56.dp)) {
                        TopBarHome(
                            userName = uiState.userName,
                            userProfile = uiState.userProfile,
                            onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                            unreadCount = unreadCount,
                            onNotificationClick = onNotificationClick
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-44).dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (uiState.canSubmitAttendance) {
                            TodayAttendanceCard(
                                attendance = uiState.shownAttendance,
                                timeZone = uiState.attendanceTimeZone,
                                isLoading = uiState.isAttendanceLoading,
                                onClick = { onEvent(HomeEvent.OnMenuClick("attendance")) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        SchedulePreviewCard(
                            entries = uiState.todaySchedule,
                            isLoading = uiState.isScheduleLoading,
                            isFailed = uiState.showScheduleError,
                            onClick = { onEvent(HomeEvent.OnMenuClick("jadwal")) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    uiState.shownViolationPoints?.let { points ->
                        Spacer(modifier = Modifier.height(16.dp))
                        OwnViolationPointsCard(
                            points = points,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    SectionHeader(
                        title = "Layanan Utama",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.clipToBounds()) {
                        HomeLeafOverlay(modifier = Modifier.padding(horizontal = 20.dp))

                        MenuGridSection(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            onMenuClick = { menuItem ->
                                onEvent(HomeEvent.OnMenuClick(menuItem.route))
                            },
                            onFeatureComingSoon = {
                                onEvent(HomeEvent.OnFeatureComingSoon)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    AnnouncementSection(
                        announcements = uiState.announcements,
                        isLoading = uiState.isAnnouncementsLoading,
                        error = uiState.shownAnnouncementsError,
                        onRetry = { onEvent(HomeEvent.RetryAnnouncements) },
                        onSeeAll = { onEvent(HomeEvent.OnSeeAllAnnouncements) },
                        onAnnouncementClick = { slug ->
                            onEvent(HomeEvent.OnAnnouncementClick(slug))
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            AnimatedVisibility(
                visible = showStickyBar,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it }
            ) {
                StickyBarHome(
                    userName = uiState.userName,
                    userProfile = uiState.userProfile,
                    onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                    unreadCount = unreadCount,
                    onNotificationClick = onNotificationClick
                )
            }
        }
    }
}
