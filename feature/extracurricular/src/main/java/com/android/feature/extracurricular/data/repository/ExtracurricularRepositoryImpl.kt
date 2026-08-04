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

    /**
     * One screen, two server surfaces, and the app has to pick.
     *
     * `submit:extracurricular` opens the student catalogue (`browse`), `own:extracurricular` opens
     * the advisor's own clubs — and the two are independent checkboxes, so a pembina may hold both.
     * Picking by permission rather than by probing for a 403 is what makes that case work: browse
     * answers such a user perfectly well, and its projection has no `advisorId`, so a screen that
     * settled for the first 200 it got would leave them unable to manage the club they advise.
     */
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

            // A pembina's own list is the only place their DRAFT clubs appear — the catalogue is
            // PUBLISHED-only — so someone who is both a pembina and a joiner is shown both, their
            // own clubs first. Everyone else reads exactly one of the two.
            val advisorClubs = if (advisor) fetchList { apiService.getExtracurriculars() } else null
            val catalogue = if (browses || !advisor) fetchList { apiService.getBrowse() } else null

            // Neither permission resolved to a usable answer: report the failure that happened
            // rather than an empty screen. The catalogue's is the more likely to be meaningful.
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
            // The club's own record first for a pembina, because it is the only projection that
            // says who advises the club — without it the management screen is unreachable even for
            // the person it belongs to. A 403 here means they advise some *other* club, so the
            // student page is still the right answer and the fall-through covers it.
            val clubId = id?.takeIf { it.isNotBlank() }
            val record = if (clubId != null && isAdvisor()) {
                retryWithBackoff { apiService.getExtracurricularById(clubId) }
            } else {
                null
            }
            val response = when {
                record != null && record.isSuccessful -> record
                else -> retryWithBackoff { apiService.getBrowseDetail(slug) }
                    // The reverse fallback still matters when the id arrived without the ability
                    // having resolved yet.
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
        // No retry: POST must not be blindly re-sent (would risk duplicate submissions).
        return try {
            val response = apiService.join(id)
            // Whatever the outcome, the membership list we hold is now stale.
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

    /**
     * `GET api/extracurriculars/me` — the caller's own memberships. Gated on the same
     * `submit:extracurricular` a student needs to join, so this is readable by exactly the
     * users whose membership the UI has to show.
     */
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
        // Always fresh: the detail screen reads this right after a join, and a cached list
        // would still say "not a member".
        when (val result = getMyMemberships(forceRefresh = true)) {
            is Resource.Success -> Resource.Success(
                result.data.orEmpty().firstOrNull { it.extracurricularId == id }
            )
            else -> Resource.Error(result.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }


    // ---------- Advisor ----------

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
            // The server validates an edit with the same schema as an add, so the identity has to
            // ride along untouched — `userId` for a member with an account, the free-text `name`
            // for one without. Sending neither fails validation even though neither is changing.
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
            // Each list is replaced whole by the server, so an untouched one is left out entirely.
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

        // The cards on the list carry the title, the banner and the schedules, so they are stale
        // whichever of those moved.
        if (result is Resource.Success) cached.clear()
        result
    }

    /**
     * Absent when unchanged, an explicit null when cleared, the value when set. The server reads
     * all three differently, and a plain nullable string could only ever say two of them.
     */
    private fun patch(now: String?, before: String?): Patchable<String> =
        if (now == before) Patchable.Unset else Patchable.ofNullable(now)

    /**
     * Collapses a write's envelope to success or the server's own message. Nothing here reads the
     * body it returns: the screen refetches the record afterwards rather than patching one row of
     * its own copy, so a partial view can never drift from the server's.
     *
     * [notFound] is what a 404 means for this particular call. It is not always the member: the
     * add-member and edit-club routes name no member at all, and their 404 is the club failing to
     * load before the permission check even runs.
     */
    private fun Response<*>.asUnit(
        notFound: String = ExtracurricularErrors.MEMBER_NOT_FOUND,
    ): Resource<Unit> = when {
        isSuccessful -> Resource.Success(Unit)
        code() == 401 -> Resource.Error(ExtracurricularErrors.SESSION_EXPIRED)
        code() == 403 -> Resource.Error(ExtracurricularErrors.NOT_ADVISOR)
        code() == 404 -> Resource.Error(notFound)
        else -> Resource.Error(ExtracurricularErrors.httpErrorWithDetail(code(), errorBody()?.string()))
    }

    /** The catch ladder every call in this class shares, so each one states only its own logic. */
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
