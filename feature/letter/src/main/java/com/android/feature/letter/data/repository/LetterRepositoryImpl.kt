package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedValue
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.letter.data.mapper.LetterMapper
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.repository.LetterRepository
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException
import java.io.IOException

// The picker asks the server for every query (SG-457), so one page is enough: typing narrows it.
internal const val RECIPIENT_PAGE_SIZE = 50

class LetterRepositoryImpl(
    private val apiService: LetterApiService,
) : LetterRepository {

    private val cachedLetters = SessionScopedValue<List<Letter>>(2 * 60 * 1000L)

    override suspend fun createLetter(reqLetter: CreateLetter): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.createLetter(request)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                // The server's own text wins; the table only fills in when it sent none.
                val fallback = LetterMessages.forCode(envelope.code) ?: ErrorMessages.httpError(response.code())
                return Resource.Error(
                    message = envelope.displayMessage(fallback),
                    fieldErrors = envelope.toFieldErrors(),
                    code = envelope.code,
                )
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val letter = LetterMapper.toDomain(body)
            if (letter == null) {
                return Resource.Error(ErrorMessages.PARSE_ERROR)
            }

            invalidateCache()
            Resource.Success(letter)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getRequestTypes(): Resource<List<RequestType>> {
        return try {
            val response = apiService.getRequestTypes()

            if (!response.isSuccessful) {
                return failure(response.code(), response.errorBody()?.string())
            }

            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR, isRefused = true)
            }

            Resource.Success(LetterMapper.toRequestTypes(body))
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getUserLetters(forceRefresh: Boolean): Resource<List<Letter>> {
        if (!forceRefresh) {
            cachedLetters.get()?.let { return Resource.Success(it) }
        }

        return try {
            val response = retryWithBackoff { apiService.getUserLetters() }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val letters = LetterMapper.toDomainList(body)
            cachedLetters.put(letters)

            Resource.Success(letters)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getListRecipients(
        search: String?,
        letterType: LetterType?
    ): Resource<List<ListRecipients>> {
        return try {
            val response = apiService.getListRecipients(
                limit = RECIPIENT_PAGE_SIZE,
                search = search?.trim()?.takeIf { it.isNotEmpty() },
                letterType = letterType?.apiKey
            )

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            val listRecipients = LetterMapper.toDomainListRecipients(body)
            Resource.Success(listRecipients)

        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getLetterDetail(letterId: String): Resource<LetterDetail> {
        return try {
            val response = apiService.getLetterById(letterId)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val letterDetail = LetterMapper.toDomain(body)
            if (letterDetail == null) {
                return Resource.Error(ErrorMessages.PARSE_ERROR)
            }

            Resource.Success(letterDetail)

        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun updateLetter(letterId: String, reqLetter: LetterActions): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.updateLetter(letterId, request)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                // The server's own text wins; the table only fills in when it sent none.
                val fallback = LetterMessages.forCode(envelope.code) ?: ErrorMessages.httpError(response.code())
                return Resource.Error(
                    message = envelope.displayMessage(fallback),
                    fieldErrors = envelope.toFieldErrors(),
                    code = envelope.code,
                )
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val letter = LetterMapper.toDomain(body)
            if (letter == null) {
                return Resource.Error(ErrorMessages.PARSE_ERROR)
            }

            invalidateCache()
            Resource.Success(letter)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun deleteLetter(letterId: String): Resource<Unit> {
        return try {
            val response = apiService.deleteLetter(letterId)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            invalidateCache()
            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getApprovals(page: Int): Resource<DispositionPage<Letter>> {
        return try {
            val response = apiService.getApprovals(page = page)

            if (!response.isSuccessful) {
                return failure(response.code(), response.errorBody()?.string())
            }

            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR, isRefused = true)
            }

            Resource.Success(LetterMapper.toApprovalsPage(body, page))
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun decideRequest(letterId: String, decision: RequestDecision): Resource<Unit> {
        return try {
            val response = apiService.decideRequest(letterId, LetterMapper.toRequest(decision))

            if (!response.isSuccessful) {
                return failure(response.code(), response.errorBody()?.string())
            }

            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR, isRefused = true)
            }

            invalidateCache()
            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    private fun <T> failure(httpCode: Int, raw: String?): Resource.Error<T> {
        val envelope = ApiErrorEnvelope.parse(raw)
        // The server's own text wins; the table only fills in when it sent none.
        val fallback = LetterMessages.forCode(envelope.code) ?: ErrorMessages.httpError(httpCode)
        return Resource.Error(
            message = envelope.displayMessage(fallback),
            isUnauthorized = httpCode == 401,
            fieldErrors = envelope.toFieldErrors(),
            isRefused = ApiErrorEnvelope.isRefusal(httpCode, raw),
            code = envelope.code,
        )
    }

    private fun invalidateCache() {
        cachedLetters.clear()
    }
}
