package com.android.feature.jadwal.domain.repository

import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry

interface JadwalRepository {

    /**
     * All timetable entries the current user is allowed to read (authenticated-only since
     * `read:schedule` was retired in CR-553). Results are cached for a short window;
     * [forceRefresh] bypasses the cache.
     */
    suspend fun getSchedules(
        forceRefresh: Boolean = false,
    ): Resource<List<ScheduleEntry>>
}
