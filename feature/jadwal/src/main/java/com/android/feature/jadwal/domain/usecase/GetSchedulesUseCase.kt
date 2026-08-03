package com.android.feature.jadwal.domain.usecase

import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.repository.JadwalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Emits the caller's own timetable (see [JadwalRepository.getSchedules] for how it is scoped),
 * preceded by a [Resource.Loading] tick so the screen can show its loading state.
 */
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
