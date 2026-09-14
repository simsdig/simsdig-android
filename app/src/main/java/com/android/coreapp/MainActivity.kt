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
        // A tap that started the app cold. Read before setContent so the nav graph's collector,
        // which is what actually navigates, finds it already queued.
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
        handleOAuthCallback(intent)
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

    /**
     * Hands the OAuth callback link to [OAuthCallbackEvent], which the sign-in flow collects.
     *
     * This is the only place `intent.data` is read. The browser returns through the verified App
     * Link on `simsdig.janjianaja.net`, and `singleTask` routes it to [onNewIntent] rather than to
     * a second instance, which is also what clears the Custom Tab off the top of the task.
     *
     * The link is consumed on the way through, exactly as the push payload is: Android re-delivers
     * the launch Intent on every configuration change, and a code left on it would be re-exchanged
     * on each recreation. Nothing is validated here — the collector matches it against the `state`
     * this device sent before it believes a word of it.
     */
    private fun handleOAuthCallback(intent: Intent?) {
        val link = intent?.data?.toString() ?: return
        intent.data = null
        OAuthCallbackEvent.emit(link)
    }
}
