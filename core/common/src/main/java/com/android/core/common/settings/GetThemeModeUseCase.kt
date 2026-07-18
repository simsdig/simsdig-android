package com.android.core.common.settings

import com.android.core.common.settings.ThemeMode
import com.android.core.common.settings.ThemeRepository
import kotlinx.coroutines.flow.Flow

class GetThemeModeUseCase(
    private val themeRepository: ThemeRepository
) {
    operator fun invoke(): Flow<ThemeMode> = themeRepository.getThemeMode()
}
