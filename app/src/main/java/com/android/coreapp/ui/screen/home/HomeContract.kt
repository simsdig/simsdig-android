package com.android.coreapp.ui.screen.home

import androidx.compose.ui.graphics.Color
import com.android.coreapp.ui.components.ToastType
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceSummary
import com.android.domain.model.currentuser.UserType

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userProfile: String? = null,
    val userType: UserType = UserType.GENERAL,
    val isSessionValid: Boolean = true,
    val isUpdateDetailVisible: Boolean = false,
    val todayAttendance: Attendance? = null,
    val isAttendanceLoading: Boolean = false,
    val attendanceError: String? = null,
    val attendanceSummary: AttendanceSummary? = null,
    val isSummaryLoading: Boolean = false,
    val summaryError: String? = null,
    val appShortName: String = "SIMSDIG",
    val schoolLogoUrl: String? = null
)

sealed interface HomeEvent {
    data object LoadUserData : HomeEvent
    data object Refresh : HomeEvent
    data object LoadAttendanceStatus : HomeEvent
    data object LoadAttendanceSummary : HomeEvent
    data object OnLogoutClick : HomeEvent
    data object OnSettingsClick : HomeEvent
    data object OnNotificationClick : HomeEvent
    data class OnMenuClick(val route: String) : HomeEvent
    data object OnFeatureComingSoon : HomeEvent
    data class ToggleUpdateDetail(val isVisible: Boolean) : HomeEvent
}

sealed interface HomeEffect {
    data class NavigateTo(val route: String, val isSingleTop: Boolean = true) : HomeEffect
    data class NavigateToLogin(val message: String? = null) : HomeEffect
    data class ShowToast(
        val message: String, 
        val type: ToastType = ToastType.INFO
    ) : HomeEffect
}

data class MenuItem(
    val icon: Int,
    val title: String,
    val backgroundColor: Color,
    val route: String,
    val requiredPermission: String? = null
)
