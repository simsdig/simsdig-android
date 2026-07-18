package com.android.core.common.settings

import com.android.core.common.Resource
import com.android.core.common.settings.SchoolSettings

interface SettingsRepository {
    suspend fun getSchoolSettings(): Resource<SchoolSettings>
}
