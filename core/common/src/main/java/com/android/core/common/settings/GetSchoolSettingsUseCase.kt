package com.android.core.common.settings

import com.android.core.common.Resource
import com.android.core.common.settings.SchoolSettings
import com.android.core.common.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetSchoolSettingsUseCase(
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): Flow<Resource<SchoolSettings>> = flow {
        emit(Resource.Loading())
        val result = settingsRepository.getSchoolSettings()
        emit(result)
    }
}
