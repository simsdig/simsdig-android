package com.android.feature.auth.ui.splash

sealed class SplashState {
    object Loading : SplashState()
    object NavigateToSchoolSelection : SplashState()
    object NavigateToHome : SplashState()
    data class Error(val message: String) : SplashState()
}
