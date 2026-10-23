package com.android.feature.calendar.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedCache
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.calendar.data.mapper.CalendarMappers.toApiDate
import com.android.feature.calendar.data.mapper.CalendarMappers.toCreateRequest
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomain
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomainList
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomainOrNull
import com.android.feature.calendar.data.mapper.CalendarMappers.toGroups
import com.android.feature.calendar.data.mapper.CalendarMappers.toRequest
import com.android.feature.calendar.data.mapper.CalendarMappers.toUpdateRequest
import com.android.feature.calendar.data.remote.CalendarApiService
import com.android.feature.calendar.data.remote.dto.CalendarEntryResponse
import com.android.feature.calendar.data.remote.dto.ConfirmationRequiredBody
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.repository.CalendarRepository
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class CalendarRepositoryImpl(
    private val apiService: CalendarApiService,
) : CalendarRepository {

    // Any write drops the cache whole: a range entry can sit in several cached months.
    private val cache = SessionScopedCache<String, List<CalendarEntry>>(CACHE_TTL_MS)

    private val gson = Gson()

    override fun getEntries(
        from: LocalDate,
        to: LocalDate,
        forceRefresh: Boolean,
    ): Flow<Resource<List<CalendarEntry>>> = flow {
        val key = "${from.toApiDate()}..${to.toApiDate()}"
        if (!forceRefresh) {
            cache.get(key)?.let { emit(Resource.Success(it)); return@flow }
        }
        emit(Resource.Loading())
        emit(
            read(call = { apiService.getEntries(from = from.toApiDate(), to = to.toApiDate()) }) { body ->
                if (body.success == false) return@read Resource.Error(body.message ?: CalendarErrors.UNEXPECTED_ERROR)
                val entries = body.result.toDomainList()
                cache.put(key, entries)
                Resource.Success(entries)
            },
        )
    }

    override fun getEntry(entryId: String): Flow<Resource<CalendarEntry>> = flow {
        emit(Resource.Loading())
        emit(read(call = { apiService.getEntry(entryId) }) { body -> body.toEntryResource() })
    }

    override fun getTargetGroups(): Flow<Resource<List<TargetGroup>>> = flow {
        emit(Resource.Loading())
        emit(
            read(call = { apiService.getTargetGroups() }) { body ->
                if (body.success == false) return@read Resource.Error(body.message ?: CalendarErrors.UNEXPECTED_ERROR)
                Resource.Success(body.result.toGroups())
            },
        )
    }

    override fun previewImpact(action: ImpactAction): Flow<Resource<CalendarImpact>> = flow {
        emit(Resource.Loading())
        emit(
            read(call = { apiService.previewImpact(action.toRequest()) }) { body ->
                val impact = body.result?.toDomain()
                    ?: return@read Resource.Error(body.message ?: CalendarErrors.EMPTY_RESPONSE)
                Resource.Success(impact)
            },
        )
    }

    override fun createEntry(draft: EntryDraft, confirm: Boolean): Flow<Resource<WriteOutcome>> = flow {
        emit(Resource.Loading())
        emit(write(call = { apiService.createEntry(draft.toCreateRequest(confirm = confirm)) }) { it.toSavedOutcome() })
    }

    override fun updateEntry(
        entryId: String,
        changes: EntryChanges,
        confirm: Boolean,
    ): Flow<Resource<WriteOutcome>> = flow {
        emit(Resource.Loading())
        emit(
            write(call = { apiService.updateEntry(entryId, changes.toUpdateRequest(confirm = confirm)) }) {
                it.toSavedOutcome()
            },
        )
    }

    override fun deleteEntry(entryId: String, confirm: Boolean): Flow<Resource<WriteOutcome>> = flow {
        emit(Resource.Loading())
        emit(write(call = { apiService.deleteEntry(entryId, confirm) }) { Resource.Success(WriteOutcome.Done(entry = null)) })
    }

    private suspend fun <Body : Any, T> read(
        call: suspend () -> Response<Body>,
        map: (Body) -> Resource<T>,
    ): Resource<T> = try {
        val response = retryWithBackoff { call() }
        val body = response.body()
        when {
            !response.isSuccessful -> Resource.Error(errorMessage(response.code(), response.errorBody()?.string()))
            body == null -> Resource.Error(CalendarErrors.EMPTY_RESPONSE)
            else -> map(body)
        }
    } catch (e: IOException) {
        Resource.Error(CalendarErrors.CONNECTION_ERROR, isOffline = true)
    } catch (e: Exception) {
        Resource.Error(e.message ?: CalendarErrors.UNEXPECTED_ERROR)
    }

    /**
     * Never retried: a create that reached the server before the connection dropped would be made
     * twice. A `409 E-420010` is a question, not a failure: NeedsConfirmation.
     */
    private suspend fun <Body> write(
        call: suspend () -> Response<Body>,
        map: (Body?) -> Resource<WriteOutcome>,
    ): Resource<WriteOutcome> = try {
        val response = call()
        if (response.isSuccessful) {
            cache.clear()
            map(response.body())
        } else {
            val raw = response.errorBody()?.string()
            confirmationRequired(raw)
                ?.let { Resource.Success(WriteOutcome.NeedsConfirmation(it)) }
                ?: Resource.Error(errorMessage(response.code(), raw))
        }
    } catch (e: IOException) {
        Resource.Error(CalendarErrors.CONNECTION_ERROR, isOffline = true)
    } catch (e: Exception) {
        Resource.Error(e.message ?: CalendarErrors.UNEXPECTED_ERROR)
    }

    /** Recognised by its registry code alone: Core may normalise the status. */
    private fun confirmationRequired(raw: String?): CalendarImpact? {
        val envelope = ApiErrorEnvelope.parse(raw)
        if (envelope.errors.none { ApiErrorCode.matches(it.code, CONFIRMATION_REQUIRED_CODE) }) return null
        return runCatching { gson.fromJson(raw, ConfirmationRequiredBody::class.java) }
            .getOrNull()?.meta?.impact?.toDomain()
    }

    private fun CalendarEntryResponse.toEntryResource(): Resource<CalendarEntry> {
        val entry = result?.toDomainOrNull() ?: return Resource.Error(message ?: CalendarErrors.EMPTY_RESPONSE)
        return Resource.Success(entry)
    }

    /** A body the app cannot read still means the save went through. */
    private fun CalendarEntryResponse?.toSavedOutcome(): Resource<WriteOutcome> =
        Resource.Success(WriteOutcome.Done(entry = this?.result?.toDomainOrNull()))

    private fun errorMessage(httpCode: Int, raw: String?): String = CalendarErrors.httpErrorWithDetail(httpCode, raw)

    private companion object {
        const val CACHE_TTL_MS = 2 * 60 * 1000L
        const val CONFIRMATION_REQUIRED_CODE = "E-420010"
    }
}
