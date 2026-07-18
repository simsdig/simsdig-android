package com.android.feature.profile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.settings.GetThemeModeUseCase
import com.android.core.common.settings.SetThemeModeUseCase
import com.android.core.common.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Theme preference for the settings screen.
 *
 * Deliberately not [com.android.feature.profile.ui.main.ProfileViewModel]: the settings route is
 * registered on the root graph, so reusing that one would build a second instance and fire its
 * profile API load just to render a theme picker. Both read the same DataStore, so the profile tab
 * still reflects any change made here.
 */
class SettingsViewModel(
    getThemeModeUseCase: GetThemeModeUseCase,
    private val setThemeModeUseCase: SetThemeModeUseCase
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = getThemeModeUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeMode.DEFAULT
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            setThemeModeUseCase(mode)
        }
    }
}
