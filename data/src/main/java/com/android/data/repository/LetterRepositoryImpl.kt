package com.android.data.repository

import com.android.data.mapper.LetterMapper
import com.android.data.source.remote.dto.response.LetterDetailResponse
import com.android.data.source.remote.dto.response.LettersResponse
import com.android.data.source.remote.retrofit.LetterApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.Letter
import com.android.domain.model.letter.LetterActions
import com.android.domain.model.letter.LetterDetail
import com.android.domain.model.letter.ListRecipients
import com.android.domain.model.letter.Presigned
import com.android.domain.repository.LetterRepository
import retrofit2.HttpException
import java.io.IOException

class LetterRepositoryImpl (
    private val apiService: LetterApiService,
) : LetterRepository {

    private var cachedLetters: List<Letter>? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun createLetter(reqLetter: CreateLetter): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.createLetter(request)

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
        if (!forceRefresh && isCacheValid()) {
            return Resource.Success(cachedLetters!!)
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
            cachedLetters = letters
            cacheTimestamp = System.currentTimeMillis()

            Resource.Success(letters)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun createPresignedURl(reqPresigned: CreatePresigned): Resource<Presigned> {
        return try {
            val request = LetterMapper.toRequest(reqPresigned)
            val response = apiService.createPresignedUrl(request)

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

            val presigned = LetterMapper.toDomain(body)
            Resource.Success(presigned)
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

    private fun isCacheValid(): Boolean {
        return cachedLetters != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
    }

    private fun invalidateCache() {
        cachedLetters = null
        cacheTimestamp = 0
    }
}
