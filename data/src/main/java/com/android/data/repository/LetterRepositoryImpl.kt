package com.android.data.repository

import com.android.data.mapper.LetterMapper
import com.android.data.source.remote.dto.response.LetterDetailResponse
import com.android.data.source.remote.dto.response.LettersResponse
import com.android.data.source.remote.retrofit.LetterApiService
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

    override suspend fun createLetter(reqLetter: CreateLetter): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.createLetter(request)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: "Failed to create letter")
            }

            val letter = LetterMapper.toDomain(body)
            if (letter == null) {
                return Resource.Error("Failed to map letter data")
            }

            Resource.Success(letter)
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun getUserLetters(): Resource<List<Letter>> {
        return try {
            val response = apiService.getUserLetters()

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: "Failed to get letters")
            }

            val letters = LetterMapper.toDomainList(body)

            Resource.Success(letters)
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun createPresignedURl(reqPresigned: CreatePresigned): Resource<Presigned> {
        return try {
            val request = LetterMapper.toRequest(reqPresigned)
            val response = apiService.createPresignedUrl(request)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: "Failed to get presigned URL")
            }

            val presigned = LetterMapper.toDomain(body)
            Resource.Success(presigned)
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun getListRecipients(): Resource<List<ListRecipients>> {
        return try {
            val response = apiService.getListRecipients()

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            val listRecipients = LetterMapper.toDomainListRecipients(body)
            Resource.Success(listRecipients)

        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun getLetterDetail(letterId: String): Resource<LetterDetail> {
        return try {
            val response = apiService.getLetterById(letterId)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: "Failed to get letter detail")
            }

            val letterDetail = LetterMapper.toDomain(body)
            if (letterDetail == null) {
                return Resource.Error("Failed to map letter detail data")
            }

            Resource.Success(letterDetail)

        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun updateLetter(letterId: String, reqLetter: LetterActions): Resource<Letter> {
        return try {
            val request = LetterMapper.toRequest(reqLetter)
            val response = apiService.updateLetter(letterId, request)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            if (body.success != true) {
                return Resource.Error(body.message ?: "Failed to update letter")
            }

            val letter = LetterMapper.toDomain(body)
            if (letter == null) {
                return Resource.Error("Failed to map letter data")
            }

            Resource.Success(letter)
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }
}
