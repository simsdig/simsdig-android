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
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.repository.LetterRepository
import retrofit2.HttpException
import java.io.IOException

class LetterRepositoryImpl(
    private val apiService: LetterApiService,
) : LetterRepository {

    private val cachedLetters = SessionScopedValue<List<Letter>>(2 * 60 * 1000L) // 2 minutes

    override suspend fun createLetter(reqLetter: CreateLetter): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.createLetter(request)

            if (!response.isSuccessful) {
                // Decomposed rather than flattened: a refusal naming `recipientIds` — "Minimal
                // harus ada 1 orang selain pemohon" (`E-350016`) — belongs under that field, not
                // in a toast floating over the whole form.
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(ErrorMessages.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors()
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

    override suspend fun getListRecipients(): Resource<List<ListRecipients>> {
        return try {
            val response = apiService.getListRecipients(limit = 1000)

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
                // Same decomposition as create — a resubmit is refused by the same field rules.
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(ErrorMessages.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors()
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

            // A 204 carries no body — `isSuccessful` above is the whole success signal, there is
            // nothing to unwrap or check a `success` flag on.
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

    private fun invalidateCache() {
        cachedLetters.clear()
    }
}
