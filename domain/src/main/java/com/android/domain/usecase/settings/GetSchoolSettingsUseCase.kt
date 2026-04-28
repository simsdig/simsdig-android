package com.android.domain.usecase.settings

import com.android.domain.common.Resource
import com.android.domain.model.schoolsettings.SchoolSettings
import com.android.domain.repository.SettingsRepository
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
