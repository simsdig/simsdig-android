package com.android.core.common.settings

import com.android.core.common.settings.ThemeMode
import com.android.core.common.settings.ThemeRepository

class SetThemeModeUseCase(
    private val themeRepository: ThemeRepository
) {
    suspend operator fun invoke(mode: ThemeMode) = themeRepository.setThemeMode(mode)
}
