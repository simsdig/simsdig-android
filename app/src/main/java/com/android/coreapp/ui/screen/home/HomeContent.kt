package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.android.coreapp.ui.screen.home.components.AnnouncementSection
import com.android.coreapp.ui.screen.home.components.AttendanceTodayCard
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.SectionHeader
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.GradientEnd
import com.android.core.designsystem.theme.GradientStart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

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
            // Paint the status-bar strip so the gradient reads edge-to-edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(GradientStart)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(scrollState)
            ) {
                // ---- Gradient header: avatar + greeting + notification ----
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(GradientStart, GradientEnd)
                            ),
                            shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                        )
                        .padding(top = 4.dp, bottom = 56.dp)
                ) {
                    TopBarHome(
                        userName = uiState.userName,
                        userProfile = uiState.userProfile,
                        onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                        onNotificationClick = { onEvent(HomeEvent.OnNotificationClick) }
                    )
                }

                // ---- Body, pulled up so the presensi card straddles the gradient ----
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-44).dp)
                ) {
                    // Hero: today's attendance is the thesis of the screen
                    AttendanceTodayCard(
                        attendance = uiState.todayAttendance,
                        isLoading = uiState.isAttendanceLoading,
                        onClick = { onEvent(HomeEvent.OnMenuClick("attendance")) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Services
                    SectionHeader(
                        title = "Layanan Utama",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    MenuGridSection(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        onMenuClick = { menuItem ->
                            onEvent(HomeEvent.OnMenuClick(menuItem.route))
                        },
                        onFeatureComingSoon = {
                            onEvent(HomeEvent.OnFeatureComingSoon)
                        },
                        userType = uiState.userType
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // Latest announcements
                    AnnouncementSection(
                        announcements = uiState.announcements,
                        isLoading = uiState.isAnnouncementsLoading,
                        onSeeAll = { onEvent(HomeEvent.OnSeeAllAnnouncements) },
                        onAnnouncementClick = { slug ->
                            onEvent(HomeEvent.OnAnnouncementClick(slug))
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
