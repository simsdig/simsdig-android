package com.android.core.common.settings

import com.android.core.common.settings.ThemeMode
import kotlinx.coroutines.flow.Flow

interface ThemeRepository {

    fun getThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}
