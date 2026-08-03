package com.android.feature.jadwal.data.repository

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserProfile
import com.android.feature.jadwal.data.mapper.ScheduleMappers
import com.android.feature.jadwal.data.remote.JadwalApiService
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.model.ScheduleScope
import com.android.feature.jadwal.domain.repository.JadwalRepository
import retrofit2.HttpException
import java.io.IOException

class JadwalRepositoryImpl(
    private val apiService: JadwalApiService,
    private val userRepository: UserRepository,
) : JadwalRepository {

    // The timetable rarely changes within a session, so cache it briefly to avoid refetching
    // every time the screen is reopened. Keyed by scope: a cached answer for one class must never
    // be served to another.
    private data class CacheEntry(
        val scope: ScheduleScope,
        val entries: List<ScheduleEntry>,
        val timestamp: Long,
    )

    private var cache: CacheEntry? = null
    private val cacheValidityDuration = 5 * 60 * 1000L // 5 minutes

    /** Resolved lazily and kept for the process — the active period only flips twice a year. */
    private var activePeriodId: String? = null

    override suspend fun getSchedules(forceRefresh: Boolean): Resource<List<ScheduleEntry>> {
        val user = userRepository.getCurrentUser(forceRefresh = forceRefresh)
        val scope = user.data?.toScheduleScope() ?: return Resource.Error(
            message = user.message ?: JadwalErrors.SCOPE_UNRESOLVED,
            isUnauthorized = (user as? Resource.Error)?.isUnauthorized == true,
        )

        // A student with no rombel has no timetable at all. Core's calendar answers them with an
        // empty feed rather than the school's, and falling back to an unfiltered read here would
        // resurrect the very bug this scoping exists to fix.
        if (scope is ScheduleScope.Unassigned) return Resource.Success(emptyList())

        if (!forceRefresh) {
            cache?.takeIf { it.scope == scope && isFresh(it) }
                ?.let { return Resource.Success(it.entries) }
        }

        return try {
            // Resolved outside the retry block: it swallows its own failures, so retrying the
            // timetable read must not keep re-asking for a period lookup that already gave up.
            val periodId = resolveActivePeriodId()

            val response = retryWithBackoff {
                apiService.getSchedules(
                    academicPeriodId = periodId,
                    classId = (scope as? ScheduleScope.OfClass)?.classId,
                    teacherId = (scope as? ScheduleScope.OfTeacher)?.teacherId,
                )
            }

            if (!response.isSuccessful) {
                return Resource.Error(
                    JadwalErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(JadwalErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: JadwalErrors.UNEXPECTED_ERROR)
            }

            val entries = ScheduleMappers.toDomainList(body)
            cache = CacheEntry(scope, entries, System.currentTimeMillis())

            Resource.Success(entries)
        } catch (e: IOException) {
            Resource.Error(JadwalErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(JadwalErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: JadwalErrors.UNEXPECTED_ERROR)
        }
    }

    /**
     * Mirrors Core's own role resolution in `calendarService.query`: Student → their class, else
     * Teacher → their own periods, else the read stays wide. The ids come from `GET api/users/me`,
     * which the session already fetches and caches, so this costs no extra round trip in practice.
     */
    private fun CurrentUser.toScheduleScope(): ScheduleScope = when (val userProfile = profile) {
        is UserProfile.Student ->
            userProfile.classId?.let { ScheduleScope.OfClass(it) } ?: ScheduleScope.Unassigned

        is UserProfile.Teacher ->
            userProfile.id.takeIf { it.isNotBlank() }?.let { ScheduleScope.OfTeacher(it) }
                ?: ScheduleScope.WholeSchool

        else -> ScheduleScope.WholeSchool
    }

    /**
     * Id of the period Core flags active, or null when it can't be determined. Null degrades to an
     * unfiltered read: a timetable that stacks two semesters is worse than one that doesn't, but it
     * still beats failing the whole screen over a secondary filter.
     */
    private suspend fun resolveActivePeriodId(): String? {
        activePeriodId?.let { return it }

        return try {
            val response = apiService.getAcademicPeriods()
            val body = response.body()?.takeIf { response.isSuccessful && it.success == true }

            body?.result
                ?.firstOrNull { it.isActive == true }
                ?.id
                ?.takeIf { it.isNotBlank() }
                ?.also { activePeriodId = it }
        } catch (e: Exception) {
            null
        }
    }

    private fun isFresh(entry: CacheEntry): Boolean =
        (System.currentTimeMillis() - entry.timestamp) < cacheValidityDuration
}
