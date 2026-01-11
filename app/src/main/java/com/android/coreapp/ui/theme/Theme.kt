package com.android.coreapp.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = PrimaryLight,
    onPrimaryContainer = PrimaryDark,

    secondary = Secondary,
    onSecondary = Color.White,
    secondaryContainer = SecondaryLight,
    onSecondaryContainer = SecondaryDark,

    tertiary = Info,
    onTertiary = Color.White,

    error = Error,
    onError = Color.White,
    errorContainer = ErrorLight,
    onErrorContainer = ErrorDark,

    background = BackgroundDefaultLight,
    onBackground = TextPrimaryLight,

    surface = BackgroundPaperLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = BackgroundGreyLight,
    onSurfaceVariant = TextSecondaryLight,

    outline = DividerLight,
    outlineVariant = InputBorderLight
)

@Composable
fun CoreAppTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color(0xFF000000).toArgb() // Black status bar
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true // Light icons
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}