package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.remote.SocialAuthApiService
import com.android.core.common.session.remote.dto.request.IdTokenBody
import com.android.core.common.session.remote.dto.request.SocialSignInRequest
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

class SocialAuthRepositoryImpl(
    private val socialAuthApiService: SocialAuthApiService
) : SocialAuthRepository {

    override suspend fun signInWithGoogle(idToken: String): Resource<String> {
        return try {
            val response = socialAuthApiService.signInSocial(
                SocialSignInRequest(idToken = IdTokenBody(token = idToken))
            )

            // 401 = ID token invalid OR the Google account is not linked to a Core account.
            if (response.code() == HTTP_UNAUTHORIZED) {
                return Resource.Error(ACCOUNT_NOT_LINKED)
            }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(httpErrorWithDetail(response.code(), msg))
            }

            val token = response.body()?.token
            if (token.isNullOrBlank()) {
                return Resource.Error(EMPTY_RESPONSE)
            }

            Resource.Success(token)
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
        // Inlined error strings, matching AuthRepositoryImpl (keeps :core:common free of a :data dep).
        const val EMPTY_RESPONSE = "Data tidak ditemukan"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
        const val ACCOUNT_NOT_LINKED =
            "Akun Google belum tertaut atau token tidak valid. Tautkan akun Google Anda di web " +
                "(Profil > Koneksi Akun Pribadi), lalu coba lagi."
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
