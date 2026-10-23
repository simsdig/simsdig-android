package com.android.feature.jadwal.domain.repository

import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry

interface JadwalRepository {

    suspend fun getSchedules(
        forceRefresh: Boolean = false,
    ): Resource<List<ScheduleEntry>>
}
