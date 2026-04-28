package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
        topBar = {
            TopBarHome(
                userName = uiState.userName,
                userProfile = uiState.userProfile,
                appShortName = uiState.appShortName,
                schoolLogoUrl = uiState.schoolLogoUrl,
                onLogoutClick = { onEvent(HomeEvent.OnLogoutClick) },
                onSettingsClick = { onEvent(HomeEvent.OnSettingsClick) },
                onNotificationClick = { onEvent(HomeEvent.OnNotificationClick) }
            )
        },
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
        ) {
            HomeHeader(
                userName = uiState.userName
            )

            Spacer(modifier = Modifier.height(8.dp))

            AttendanceAlertWidget(
                show = showAlert,
                text = if (attendance?.checkInAt == null) {
                    "Anda belum melakukan presensi hari ini"
                } else {
                    "Anda belum melakukan presensi keluar hari ini"
                }
            )

            Spacer(
                modifier = Modifier.height(
                    if (showAlert) 12.dp else 0.dp
                )
            )

            AttendanceSummaryWidget(
                summary = uiState.attendanceSummary,
                isLoading = uiState.isSummaryLoading,
                errorMessage = uiState.summaryError,
                showBusinessTrip = uiState.userType == UserType.TEACHER || uiState.userType == UserType.STAFF,
                onRetry = { onEvent(HomeEvent.LoadAttendanceSummary) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            MenuGridSection(
                modifier = Modifier,
                onMenuClick = { menuItem ->
                    onEvent(HomeEvent.OnMenuClick(menuItem.route))
                },
                onFeatureComingSoon = {
                    onEvent(HomeEvent.OnFeatureComingSoon)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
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
