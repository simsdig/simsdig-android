package com.android.core.common.upload

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.upload.remote.PresignedApiService
import retrofit2.HttpException
import java.io.IOException

internal class UploadRepositoryImpl(
    private val apiService: PresignedApiService
) : UploadRepository {

    override suspend fun createPresignedUrl(reqPresigned: CreatePresigned): Resource<Presigned> {
        return try {
            val request = PresignedMapper.toRequest(reqPresigned)
            val response = apiService.createPresignedUrl(request)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body() ?: return Resource.Error(ERR_EMPTY)

            if (body.success != true) {
                return Resource.Error(body.message ?: ERR_UNEXPECTED)
            }

            Resource.Success(PresignedMapper.toDomain(body))
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ERR_SERVER)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }
    }

    /**
     * The server's own explanation, envelope message plus field-level detail.
     *
     * Reading only `message` hid which field /presigned objected to, and this endpoint rejects on
     * exact enum values (`type`, `fileType`) and on `fileSize` — precisely the things a caller gets
     * wrong. An upload refused for an unaccepted `type` reported nothing but "Terjadi kesalahan:
     * 400", which is how the attendance photo went on failing silently.
     */
    private fun httpErrorWithDetail(code: Int, detail: String?): String {
        val envelope = ApiErrorEnvelope.parse(detail)
        val fields = envelope.fieldErrors.mapNotNull { error ->
            // The offending field is named here, unlike everywhere else: the caller of /presigned is
            // the app itself, so "fileType: ..." is the only thing that says which argument was wrong.
            error.display()?.let { "${error.field}: $it" }
        }
        val shown = (envelope.rootErrors.mapNotNull { it.display() } + fields).distinct()
        if (shown.isNotEmpty()) return shown.joinToString(" — ")
        return envelope.displayMessage(ApiErrorEnvelope.httpError(code))
    }

    private companion object {
        const val ERR_EMPTY = "Data tidak ditemukan"
        const val ERR_SERVER = "Terjadi kesalahan server"
        const val ERR_CONNECTION = "Masalah koneksi internet"
        const val ERR_UNEXPECTED = "Terjadi kesalahan tidak terduga"
    }
}
