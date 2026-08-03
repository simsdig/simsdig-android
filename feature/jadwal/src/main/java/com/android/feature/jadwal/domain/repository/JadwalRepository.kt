package com.android.feature.jadwal.domain.repository

import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry

interface JadwalRepository {

    /**
     * The current user's own timetable for the active academic period — their rombel's if they are a
     * student, the periods they personally teach if they are a teacher, and the whole school's for
     * anyone with no place in it (staff, admin), which is the same resolution Core applies to
     * `GET api/calendar`. See [com.android.feature.jadwal.domain.model.ScheduleScope].
     *
     * `GET api/schedules` needs only a session, no permission, so the entry points into this feature
     * are ungated too. Results are cached per scope for a short window; [forceRefresh] bypasses the
     * cache and re-reads the caller's own profile with it.
     */
    suspend fun getSchedules(
        forceRefresh: Boolean = false,
    ): Resource<List<ScheduleEntry>>
}
