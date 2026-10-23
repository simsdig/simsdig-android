package com.android.feature.jadwal.domain.usecase

import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.repository.JadwalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetSchedulesUseCase(
    private val repository: JadwalRepository,
) {
    operator fun invoke(
        forceRefresh: Boolean = false,
    ): Flow<Resource<List<ScheduleEntry>>> = flow {
        emit(Resource.Loading())
        emit(repository.getSchedules(forceRefresh = forceRefresh))
    }
}
