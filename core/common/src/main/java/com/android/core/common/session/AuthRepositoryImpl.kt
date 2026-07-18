package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.mapper.AuthMapper
import com.android.core.common.session.model.SessionResp
import com.android.core.common.session.remote.AuthApiService
import com.android.core.common.session.remote.dto.request.SignOutRequest
import kotlinx.coroutines.delay
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

class AuthRepositoryImpl(
    private val authApiService: AuthApiService
) : AuthRepository {

    override suspend fun getSession(): Resource<SessionResp> {
        return try {
            val response = retryWithBackoff { authApiService.getSession() }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(EMPTY_RESPONSE)
            }

            if (body.user == null) {
                return Resource.Error(SESSION_DATA_MISSING)
            }

            val session = AuthMapper.toDomain(body)
            Resource.Success(session)
        }  catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    override suspend fun signOut(success: Boolean): Resource<Boolean> {
        return try {
            val response = authApiService.signOut(
                SignOutRequest(success = success)
            )

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body() ?: return Resource.Error(EMPTY_RESPONSE)

            if (body.success == true) {
                Resource.Success(true)
            } else {
                Resource.Error(SIGN_OUT_FAILED)
            }
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    private companion object {
        // Inlined from :data's ErrorMessages so :core:common stays free of a :data dependency.
        const val EMPTY_RESPONSE = "Data tidak ditemukan"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
        const val SIGN_OUT_FAILED = "Gagal keluar, coba lagi"
        const val SESSION_DATA_MISSING = "Data sesi tidak ditemukan"
    }
}

private fun httpErrorWithDetail(code: Int, detail: String?): String {
    val fallback = "Terjadi kesalahan: $code"
    if (detail.isNullOrBlank()) return fallback
    return try {
        JSONObject(detail).optString("message", "").ifBlank { fallback }
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately. Inlined from :data's RetryUtils so
 * :core:common stays free of a :data dependency.
 */
private suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
