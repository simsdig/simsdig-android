package com.android.feature.extracurricular.data.repository

import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.access.Ability
import com.android.core.common.cache.SessionScopedValue
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.feature.extracurricular.data.mapper.ExtracurricularMappers
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularFaqPayload
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularProgramPayload
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularSchedulePayload
import com.android.feature.extracurricular.data.remote.dto.MemberPayload
import com.android.feature.extracurricular.data.remote.dto.ReviewMemberPayload
import com.android.feature.extracurricular.data.remote.dto.UpdateExtracurricularPayload
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.first
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ExtracurricularRepositoryImpl(
    private val apiService: ExtracurricularApiService,
    private val sessionRepository: SessionRepository,
) : ExtracurricularRepository {

    private val cached = SessionScopedValue<List<Extracurricular>>(2 * 60 * 1000L) // 2 minutes
    private val cachedMemberships = SessionScopedValue<List<ExtracurricularMembership>>(2 * 60 * 1000L)

    /** Picked by permission, not by probing for a 403: a pembina holding both would get browse's 200, which has no advisorId, and could not manage the club. */
    private suspend fun canBrowseCatalogue(): Boolean =
        ability().canExactly(AccessCatalog.submitExtracurricular)

    private suspend fun isAdvisor(): Boolean = ability().can(AccessCatalog.ownExtracurricular)

    private suspend fun ability(): Ability = sessionRepository.getAbilityFlow().first()

    override suspend fun getExtracurriculars(forceRefresh: Boolean): Resource<List<Extracurricular>> {
        if (!forceRefresh) {
            cached.get()?.let { return Resource.Success(it) }
        }
        return try {
            val advisor = isAdvisor()
            val browses = canBrowseCatalogue()

            val advisorClubs = if (advisor) fetchList { apiService.getExtracurriculars() } else null
            val catalogue = if (browses || !advisor) fetchList { apiService.getBrowse() } else null

            val failure = listOfNotNull(catalogue, advisorClubs).firstOrNull { it is Resource.Error }
            val lists = listOfNotNull(advisorClubs, catalogue).mapNotNull { (it as? Resource.Success)?.data }
            if (lists.isEmpty()) {
                return failure as? Resource.Error ?: Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)
            }

            val items = lists.flatten().distinctBy { it.id }
            cached.put(items)

            Resource.Success(items)
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    private suspend fun fetchList(
        call: suspend () -> Response<ExtracurricularListResponse>,
    ): Resource<List<Extracurricular>> {
        val response = retryWithBackoff { call() }

        if (!response.isSuccessful) {
            return Resource.Error(
                ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
            )
        }

        val body = response.body() ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)
        if (body.success != true) {
            return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
        return Resource.Success(ExtracurricularMappers.toDomainList(body))
    }

    override suspend fun getExtracurricularDetail(slug: String, id: String?): Resource<ExtracurricularDetail> {
        return try {
            val clubId = id?.takeIf { it.isNotBlank() }
            val record = if (clubId != null && isAdvisor()) {
                retryWithBackoff { apiService.getExtracurricularById(clubId) }
            } else {
                null
            }
            val response = when {
                record != null && record.isSuccessful -> record
                else -> retryWithBackoff { apiService.getBrowseDetail(slug) }
                    .let { browse ->
                        if (browse.code() == 403 && clubId != null && record == null) {
                            retryWithBackoff { apiService.getExtracurricularById(clubId) }
                        } else {
                            browse
                        }
                    }
            }

            if (!response.isSuccessful) {
                if (response.code() == 404) return Resource.Error(ExtracurricularErrors.NOT_FOUND)
                return Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            Resource.Success(ExtracurricularMappers.toDomain(dto))
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun join(id: String): Resource<JoinOutcome> {
        // No retry: POST must not be blindly re-sent (duplicate submissions).
        return try {
            val response = apiService.join(id)
            cachedMemberships.clear()
            when (response.code()) {
                200, 201 -> {
                    val status = MemberStatus.fromApiKey(response.body()?.result?.status)
                    Resource.Success(JoinOutcome.Applied(status))
                }
                409 -> Resource.Success(JoinOutcome.AlreadyApplied)
                401 -> Resource.Error(ExtracurricularErrors.SESSION_EXPIRED)
                404 -> Resource.Error(ExtracurricularErrors.NOT_FOUND)
                else -> Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMyMemberships(forceRefresh: Boolean): Resource<List<ExtracurricularMembership>> {
        if (!forceRefresh) {
            cachedMemberships.get()?.let { return Resource.Success(it) }
        }
        return try {
            val response = retryWithBackoff { apiService.getMyMemberships() }

            if (!response.isSuccessful) {
                return Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
            }

            val items = ExtracurricularMappers.toMembershipList(body)
            cachedMemberships.put(items)

            Resource.Success(items)
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMembershipStatus(id: String): Resource<ExtracurricularMembership?> =
        when (val result = getMyMemberships(forceRefresh = true)) {
            is Resource.Success -> Resource.Success(
                result.data.orEmpty().firstOrNull { it.extracurricularId == id }
            )
            else -> Resource.Error(result.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }

    override suspend fun getManagedClub(id: String): Resource<ExtracurricularDetail> = safeCall {
        val response = retryWithBackoff { apiService.getExtracurricularById(id) }

        if (!response.isSuccessful) {
            if (response.code() == 404) return@safeCall Resource.Error(ExtracurricularErrors.NOT_FOUND)
            return@safeCall Resource.Error(
                ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
            )
        }

        val dto = response.body()?.result
            ?: return@safeCall Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

        Resource.Success(ExtracurricularMappers.toDomain(dto))
    }

    override suspend fun reviewMember(
        clubId: String,
        memberId: String,
        approve: Boolean,
        note: String?,
    ): Resource<Unit> = safeCall {
        apiService.reviewMember(
            id = clubId,
            memberId = memberId,
            payload = ReviewMemberPayload(
                status = if (approve) "APPROVED" else "REJECTED",
                note = note?.takeIf { it.isNotBlank() },
            ),
        ).asUnit()
    }

    override suspend fun updateMemberRole(
        clubId: String,
        member: ExtracurricularMember,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> = safeCall {
        val memberId = member.id
            ?: return@safeCall Resource.Error(ExtracurricularErrors.MEMBER_NOT_EDITABLE)

        apiService.updateMember(
            id = clubId,
            memberId = memberId,
            // The identity (userId or name) rides along untouched: the edit schema equals the add schema.
            payload = MemberPayload(
                userId = member.userId,
                name = if (member.userId == null) member.name else null,
                role = role.apiKey,
                roleLabel = roleLabel?.takeIf { it.isNotBlank() },
            ),
        ).asUnit()
    }

    override suspend fun removeMember(clubId: String, memberId: String): Resource<Unit> = safeCall {
        apiService.removeMember(id = clubId, memberId = memberId).asUnit()
    }

    override suspend fun addExternalMember(
        clubId: String,
        name: String,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> = safeCall {
        apiService.addMember(
            id = clubId,
            payload = MemberPayload(
                name = name,
                role = role.apiKey,
                roleLabel = roleLabel?.takeIf { it.isNotBlank() },
            ),
        ).asUnit(notFound = ExtracurricularErrors.NOT_FOUND)
    }

    override suspend fun updateClub(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit> = safeCall {
        val before = ExtracurricularDraft.from(original)
        if (draft == before) return@safeCall Resource.Success(Unit)

        val payload = UpdateExtracurricularPayload(
            title = draft.title.takeIf { it != before.title },
            shortDescription = draft.shortDescription.takeIf { it != before.shortDescription },
            status = if (draft.isPublished != before.isPublished) {
                if (draft.isPublished) "PUBLISHED" else "DRAFT"
            } else {
                null
            },
            image = patch(draft.imageKey, before.imageKey),
            registrationUrl = patch(draft.registrationUrl, before.registrationUrl),
            contactPhone = patch(draft.contactPhone, before.contactPhone),
            contactEmail = patch(draft.contactEmail, before.contactEmail),
            instagramUrl = patch(draft.instagramUrl, before.instagramUrl),
            whatsappUrl = patch(draft.whatsappUrl, before.whatsappUrl),
            youtubeUrl = patch(draft.youtubeUrl, before.youtubeUrl),
            facebookUrl = patch(draft.facebookUrl, before.facebookUrl),
            // The server replaces each list whole, so an untouched one is left out.
            schedules = draft.schedules.takeIf { it != before.schedules }?.map {
                ExtracurricularSchedulePayload(
                    dayOfWeek = it.dayOfWeek,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    location = it.location?.takeIf { location -> location.isNotBlank() },
                )
            },
            programs = draft.programs.takeIf { it != before.programs }?.map {
                ExtracurricularProgramPayload(
                    title = it.title,
                    description = it.description?.takeIf { text -> text.isNotBlank() },
                    image = it.imageKey,
                )
            },
            faqs = draft.faqs.takeIf { it != before.faqs }?.map {
                ExtracurricularFaqPayload(question = it.question, answer = it.answer)
            },
        )

        val result = apiService.updateExtracurricular(id = clubId, payload = payload)
            .asUnit(notFound = ExtracurricularErrors.NOT_FOUND)

        if (result is Resource.Success) cached.clear()
        result
    }

    /** Absent when unchanged, explicit null when cleared, the value when set. */
    private fun patch(now: String?, before: String?): Patchable<String> =
        if (now == before) Patchable.Unset else Patchable.ofNullable(now)

    /** [notFound] differs per call: for add-member and edit-club a 404 is the club failing to load, not the member. */
    private fun Response<*>.asUnit(
        notFound: String = ExtracurricularErrors.MEMBER_NOT_FOUND,
    ): Resource<Unit> = when {
        isSuccessful -> Resource.Success(Unit)
        code() == 401 -> Resource.Error(ExtracurricularErrors.SESSION_EXPIRED)
        code() == 403 -> Resource.Error(ExtracurricularErrors.NOT_ADVISOR)
        code() == 404 -> Resource.Error(notFound)
        else -> Resource.Error(ExtracurricularErrors.httpErrorWithDetail(code(), errorBody()?.string()))
    }

    private suspend inline fun <T> safeCall(block: () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: IOException) {
        Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
    } catch (e: HttpException) {
        Resource.Error(ExtracurricularErrors.SERVER_ERROR)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
    }
}
