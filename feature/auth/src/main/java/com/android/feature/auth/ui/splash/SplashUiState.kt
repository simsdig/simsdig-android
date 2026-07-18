package com.android.feature.auth.ui.splash

/**
 * Splash is a state-driven navigation gate (no user intents): [SplashViewModel] resolves the
 * session on start and emits the next destination, which [SplashScreen] observes and routes to.
 */
sealed class SplashState {
    object Loading : SplashState()
    object NavigateToSchoolSelection : SplashState()
    object NavigateToLogin : SplashState()
    object NavigateToHome : SplashState()
    data class Error(val message: String) : SplashState()
}
