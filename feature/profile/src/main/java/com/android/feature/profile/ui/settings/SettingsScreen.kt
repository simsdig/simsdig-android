package com.android.feature.profile.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.android.core.common.settings.ThemeMode
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.profile.ui.components.ThemeSettingItem
import com.android.feature.profile.ui.components.TopBarGeneral

/**
 * "Pengaturan" — reached from the gear in [com.android.feature.profile.ui.components.TopBarProfile].
 *
 * Stateless by design: the theme mode and its setter come from the profile tab's ViewModel, so this
 * screen needs no ViewModel of its own.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopBarGeneral(
                title = "Pengaturan",
                onBackClick = onBackClick
            )
        },
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BackgroundDefaultLight)
                .padding(horizontal = 20.dp)
                // The settings card is a single column of rows: bounded and centred on a tablet,
                // untouched on a phone.
                .contentWidth()
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BackgroundPaperLight)
                    .padding(horizontal = 16.dp)
            ) {
                ThemeSettingItem(
                    currentMode = themeMode,
                    onModeSelected = onThemeSelected
                )
            }
        }
    }
}

@AdaptivePreviews
@Composable
private fun SettingsScreenPreview() {
    CoreAppTheme(darkTheme = false) {
        SettingsScreen(
            themeMode = ThemeMode.SYSTEM,
            onThemeSelected = {},
            onBackClick = {}
        )
    }
}
