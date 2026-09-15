package com.android.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Internal, not private, so the theme unit tests can read the schemes back.
internal val LightColorScheme = lightColorScheme(
    primary = Primary500,
    onPrimary = White,
    primaryContainer = Primary100,
    onPrimaryContainer = Primary900,

    secondary = Secondary500,
    onSecondary = White,
    secondaryContainer = Secondary100,
    onSecondaryContainer = LightMainColor,

    tertiary = Info500,
    onTertiary = White,

    error = Error500,
    onError = White,
    errorContainer = Error100,
    onErrorContainer = Error900,

    background = LightBodyBg,
    onBackground = LightTextPrimary,

    surface = LightPaperBg,
    onSurface = LightTextPrimary,
    surfaceVariant = LightActionSelected,
    onSurfaceVariant = LightTextSecondary,
    // Tonal tiers from the neutral ramp; kept identical to LightAppColors.surfaceContainer*. Left
    // unset, M3 components that default to a tier (dialogs, menus, sheets) fall back to the
    // purple-tinted baseline.
    surfaceContainerLowest = White,
    surfaceContainerLow = LightGreyLight,
    surfaceContainer = LightActionHover,
    surfaceContainerHigh = LightActionFocus,
    surfaceContainerHighest = LightDivider,

    outline = LightOutlineBorder,
    outlineVariant = LightDivider,
    scrim = LightBackdrop,
)

internal val DarkColorScheme = darkColorScheme(
    primary = Primary400,
    onPrimary = Primary900,
    primaryContainer = Primary800,
    onPrimaryContainer = Primary100,

    secondary = Secondary400,
    onSecondary = DarkMainColor,
    secondaryContainer = Secondary800,
    onSecondaryContainer = Secondary100,

    tertiary = Info400,
    onTertiary = Info900,

    error = Error400,
    onError = Error900,
    errorContainer = Error800,
    onErrorContainer = Error100,

    // Transparent so the app-root gradient (painted in MainActivity) shows through every screen;
    // opaque body fills use BackgroundBodySolid instead. Light stays a flat LightBodyBg.
    background = Color.Transparent,
    onBackground = DarkTextPrimary,

    surface = DarkPaperBg,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkActionSelected,
    onSurfaceVariant = DarkTextSecondary,
    // Kept identical to DarkAppColors.surfaceContainer*.
    surfaceContainerLowest = DarkBodyBg,
    surfaceContainerLow = DarkPaperBg,
    surfaceContainer = DarkTableHeader,
    surfaceContainerHigh = DarkActionHover,
    surfaceContainerHighest = DarkActionSelected,

    outline = DarkOutlineBorder,
    outlineVariant = DarkDivider,
    scrim = DarkBackdrop,
)

@Composable
fun CoreAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val appColors = if (darkTheme) DarkAppColors else LightAppColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color(0x00FFFFFF).toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = CoreAppShapes,
            content = content
        )
    }
}
