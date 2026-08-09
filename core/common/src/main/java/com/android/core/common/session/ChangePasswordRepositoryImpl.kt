package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.session.remote.ChangePasswordApiService
import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import retrofit2.HttpException
import java.io.IOException

/**
 * Mirrors [SocialAuthRepositoryImpl]: a synchronous `Resource` result with HTTP-status-aware error
 * mapping. Error strings are inlined (Indonesian) to keep :core:common free of a :data dependency,
 * consistent with the other session repositories.
 */
class ChangePasswordRepositoryImpl(
    private val apiService: ChangePasswordApiService
) : ChangePasswordRepository {

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        revokeOtherSessions: Boolean
    ): Resource<String?> {
        return try {
            val response = apiService.changePassword(
                ChangePasswordRequest(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                    revokeOtherSessions = revokeOtherSessions
                )
            )

            if (!response.isSuccessful) {
                val body = response.errorBody()?.string()
                // TEMP DEBUG: surface the raw Better Auth error body so the 401 cause is unambiguous.
                android.util.Log.w("ChangePwdDebug", "HTTP ${response.code()} body=$body")
                val serverMessage = parseErrorMessage(body)
                // 401 di /api/auth/* adalah error domain (bukan session expiry). Tampilkan pesan asli
                // server bila ada — bisa "invalid password", "no credential", dll — jatuh ke pesan
                // default "kata sandi lama salah" hanya bila body kosong/tak terparse.
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return Resource.Error(serverMessage ?: WRONG_CURRENT_PASSWORD)
                }
                return Resource.Error(serverMessage ?: httpFallback(response.code()))
            }

            // Sukses: token bisa berotasi (mis. revokeOtherSessions=true) atau null bila tidak.
            Resource.Success(response.body()?.token)
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val WRONG_CURRENT_PASSWORD = "Kata sandi lama salah"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    }
}

/**
 * Extracts a user-friendly message from the Better Auth error envelope
 * `{ success:false, message, errors:[{field,message}] }`. Prefers the first field error, falling
 * back to `message`; returns null when the body cannot be parsed.
 */
private fun parseErrorMessage(body: String?): String? {
    val envelope = ApiErrorEnvelope.parse(body)
    envelope.errors.firstOrNull()?.display()?.let { return it }
    return ApiError.withCode(envelope.message, envelope.code)
}

private fun httpFallback(code: Int): String = ApiErrorEnvelope.httpError(code)
