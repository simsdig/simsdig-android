package com.android.coreapp.ui.screen.home

import androidx.compose.ui.graphics.Color
import com.android.coreapp.ui.components.ToastType

data class HomeUiState(
    val isLoading: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userProfile: String? = null,
    val isSessionValid: Boolean = true,
    val isUpdateDetailVisible: Boolean = false
)

sealed interface HomeEvent {
    data object LoadUserData : HomeEvent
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
