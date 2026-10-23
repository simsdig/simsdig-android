package com.android.feature.jadwal.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedCache
import com.android.core.common.cache.SessionScopedValue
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

    private val cache = SessionScopedCache<ScheduleScope, List<ScheduleEntry>>(5 * 60 * 1000L)

    private val activePeriodId = SessionScopedValue<String>(ttlMillis = Long.MAX_VALUE)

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
            cache.get(scope)?.let { return Resource.Success(it) }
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
            cache.put(scope, entries)

            Resource.Success(entries)
        } catch (e: IOException) {
            Resource.Error(JadwalErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(JadwalErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: JadwalErrors.UNEXPECTED_ERROR)
        }
    }

    private fun CurrentUser.toScheduleScope(): ScheduleScope = when (val userProfile = profile) {
        is UserProfile.Student ->
            userProfile.classId?.let { ScheduleScope.OfClass(it) } ?: ScheduleScope.Unassigned

        is UserProfile.Teacher ->
            userProfile.id.takeIf { it.isNotBlank() }?.let { ScheduleScope.OfTeacher(it) }
                ?: ScheduleScope.WholeSchool

        else -> ScheduleScope.WholeSchool
    }

    private suspend fun resolveActivePeriodId(): String? {
        activePeriodId.get()?.let { return it }

        return try {
            val response = apiService.getAcademicPeriods()
            val body = response.body()?.takeIf { response.isSuccessful && it.success == true }

            body?.result
                ?.firstOrNull { it.isActive == true }
                ?.id
                ?.takeIf { it.isNotBlank() }
                ?.also { activePeriodId.put(it) }
        } catch (e: Exception) {
            null
        }
    }
}
