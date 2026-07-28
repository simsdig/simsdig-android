package com.android.coreapp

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
}
