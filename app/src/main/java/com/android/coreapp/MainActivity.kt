package com.android.coreapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.android.core.designsystem.components.toast.GlobalToast
import com.android.core.common.oauth.OAuthCallbackEvent
import com.android.core.notification.push.PushNavigationEvent
import com.android.core.notification.push.PushPayload
import com.android.coreapp.ui.components.permission.NotificationPermissionRequester
import com.android.coreapp.ui.navigation.NavigationGraph
import com.android.coreapp.ui.navigation.Screen
import com.android.core.designsystem.theme.AppBackgroundBrush
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.coreapp.theme.ThemeViewModel
import com.android.core.common.settings.ThemeMode
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handlePushIntent(intent)
        handleOAuthCallback(intent)
        setContent {
            val themeViewModel: ThemeViewModel = koinViewModel()
            val themeMode by themeViewModel.themeMode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CoreAppTheme(darkTheme = darkTheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AppBackgroundBrush)
                ) {
                    NavigationGraph(
                        startDestination = Screen.Splash.route
                    )
                    GlobalToast()
                    NotificationPermissionRequester()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePushIntent(intent)
        handleOAuthCallback(intent)
    }

    private fun handlePushIntent(intent: Intent?) {
        val message = PushPayload.fromIntent(intent) ?: return
        PushPayload.consume(intent)
        PushNavigationEvent.emit(message)
    }

    /**
     * Only place `intent.data` is read. The verified App Link returns through singleTask [onNewIntent], which also clears the Custom Tab.
     * The link is consumed here: Android re-delivers the launch Intent on recreation, and a left-over code would be re-exchanged.
     */
    private fun handleOAuthCallback(intent: Intent?) {
        val link = intent?.data?.toString() ?: return
        intent.data = null
        OAuthCallbackEvent.emit(link)
    }
}
