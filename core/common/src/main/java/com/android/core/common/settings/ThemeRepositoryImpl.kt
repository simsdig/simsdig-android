package com.android.core.common.settings

import com.android.core.common.session.AuthPreferences
import com.android.core.common.settings.ThemeMode
import com.android.core.common.settings.ThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ThemeRepositoryImpl(
    private val authPreferences: AuthPreferences
) : ThemeRepository {

    override fun getThemeMode(): Flow<ThemeMode> {
        return authPreferences.getThemeModeFlow().map { ThemeMode.fromStorage(it) }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        authPreferences.saveThemeMode(mode.name)
    }
}
