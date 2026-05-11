package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.android.coreapp.ui.screen.home.components.AttendanceSummaryWidget
import com.android.coreapp.ui.screen.home.components.BannerSection
import com.android.coreapp.ui.screen.home.components.AttendanceStatusWidget
import com.android.coreapp.ui.screen.home.components.AttendanceAlertWidget
import com.android.coreapp.ui.screen.home.components.HomeHeader
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.coreapp.ui.screen.home.components.UpdateDetailSheet
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.GradientEnd
import com.android.coreapp.ui.theme.GradientStart
import com.android.domain.model.currentuser.UserType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState()

    val attendance = uiState.todayAttendance

    val showAlert = !uiState.isAttendanceLoading && (
            attendance?.checkInAt == null ||
                    (attendance?.checkInAt != null && attendance.checkOutAt == null)
            )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0.dp),
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onEvent(HomeEvent.Refresh) },
            modifier = Modifier.fillMaxSize()
        ) {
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
                Box(modifier = Modifier.fillMaxWidth()) {
                    // 1. The Premium Backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(GradientStart, GradientEnd)
                                ),
                                shape = RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp)
                            )
                    )

                    // 2. The Content
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TopBarHome(
                            userName = uiState.userName,
                            userProfile = uiState.userProfile,
                            appShortName = uiState.appShortName,
                            schoolLogoUrl = uiState.schoolLogoUrl,
                            onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                            onSettingsClick = { onEvent(HomeEvent.OnSettingsClick) },
                            onNotificationClick = { onEvent(HomeEvent.OnNotificationClick) },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        HomeHeader(
                            userName = uiState.userName,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                            AttendanceAlertWidget(
                                show = showAlert,
                                text = if (attendance?.checkInAt == null) {
                                    "Anda belum melakukan presensi hari ini"
                                } else {
                                    "Anda belum melakukan presensi keluar hari ini"
                                },
                                onClick = { onEvent(HomeEvent.OnMenuClick("attendance")) }
                            )

                            Spacer(
                                modifier = Modifier.height(
                                    if (showAlert) 16.dp else 0.dp
                                )
                            )

                            AttendanceSummaryWidget(
                                summary = uiState.attendanceSummary,
                                isLoading = uiState.isSummaryLoading,
                                errorMessage = uiState.summaryError,
                                showBusinessTrip = uiState.userType == UserType.TEACHER || uiState.userType == UserType.STAFF,
                                onRetry = { onEvent(HomeEvent.LoadAttendanceSummary) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                MenuGridSection(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    onMenuClick = { menuItem ->
                        onEvent(HomeEvent.OnMenuClick(menuItem.route))
                    },
                    onFeatureComingSoon = {
                        onEvent(HomeEvent.OnFeatureComingSoon)
                    }
                )

                Spacer(modifier = Modifier.height(40.dp))
            }
        }

        if (uiState.isUpdateDetailVisible) {
            ModalBottomSheet(
                onDismissRequest = { onEvent(HomeEvent.ToggleUpdateDetail(false)) },
                sheetState = sheetState,
                containerColor = BackgroundPaperLight,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = null
            ) {
                UpdateDetailSheet(
                    onDismiss = { onEvent(HomeEvent.ToggleUpdateDetail(false)) }
                )
            }
        }
    }
}
