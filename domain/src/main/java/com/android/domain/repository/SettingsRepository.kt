package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.SchoolSettings

interface SettingsRepository {
    suspend fun getSchoolSettings(): Resource<SchoolSettings>
}
