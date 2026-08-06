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
        // A tap that started the app cold. Read before setContent so the nav graph's collector,
        // which is what actually navigates, finds it already queued.
        handlePushIntent(intent)
        setContent {
            val themeViewModel: ThemeViewModel = koinViewModel()
            val themeMode by themeViewModel.themeMode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CoreAppTheme(darkTheme = darkTheme) {
                // The XML windowBackground is light-only, so anything the UI
                // leaves unpainted (e.g. behind the bottom bar's rounded top
                // corners) would show white in dark mode. Paint the root here.
                // In dark mode this brush is the #161B22 -> #0D1117 gradient every
                // screen sits on (their containers are transparent); light stays flat.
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

    /** A tap while the app was already running — `singleTask` routes it here, not to a new instance. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePushIntent(intent)
    }

    /**
     * Hands a tapped notification to [PushNavigationEvent], which the nav graph collects.
     *
     * The Intent is consumed on the way through: the launcher Intent is re-delivered on every
     * configuration change, and without stripping the payload the same tap would re-navigate each
     * time the Activity is recreated.
     */
    private fun handlePushIntent(intent: Intent?) {
        val message = PushPayload.fromIntent(intent) ?: return
        PushPayload.consume(intent)
        PushNavigationEvent.emit(message)
    }
}
