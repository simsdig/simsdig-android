package com.android.core.common.session

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.session.remote.SocialAuthApiService
import com.android.core.common.session.remote.dto.request.IdTokenBody
import com.android.core.common.session.remote.dto.request.SocialSignInRequest
import retrofit2.HttpException
import java.io.IOException

/**
 * Stage 2 of the native Google sign-in: trades the Google ID token for a Core bearer.
 *
 * Every non-success outcome is logged with its HTTP status and body under the tag the other stages
 * share (AND-101). The sign-in fails intermittently for reasons outside the buckets already mapped
 * below, and this is the only place that holds the status and body needed to tell a WAF challenge
 * or an origin-check rejection apart from a domain error. The ID token itself is never logged — it
 * is a credential.
 */
class SocialAuthRepositoryImpl(
    private val socialAuthApiService: SocialAuthApiService
) : SocialAuthRepository {

    override suspend fun signInWithGoogle(idToken: String): Resource<String> {
        return try {
            val response = socialAuthApiService.signInSocial(
                SocialSignInRequest(idToken = IdTokenBody(token = idToken))
            )

            // 401 = ID token invalid OR the Google account is not linked to a Core account.
            // A "signup disabled" message specifically means no Core account exists for this
            // identity at all (self-registration is off) — distinct from a stale/invalid token.
            if (response.code() == HTTP_UNAUTHORIZED) {
                val body = response.errorBody()?.string()
                Log.w(TAG, "$STAGE HTTP 401: $body")
                val message = extractMessage(body)
                return if (message == SIGNUP_DISABLED_MESSAGE) {
                    Resource.Error(ACCOUNT_NOT_REGISTERED)
                } else {
                    Resource.Error(ACCOUNT_NOT_LINKED)
                }
            }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                // The bucket nothing explains yet: a WAF challenge, an origin-check rejection or a
                // 5xx all land here, and only the status plus body tells them apart.
                Log.w(TAG, "$STAGE HTTP ${response.code()}: $msg")
                return Resource.Error(httpErrorWithDetail(response.code(), msg))
            }

            val token = response.body()?.token
            if (token.isNullOrBlank()) {
                Log.w(TAG, "$STAGE HTTP ${response.code()} with no token in the body")
                return Resource.Error(EMPTY_RESPONSE)
            }

            Log.d(TAG, "$STAGE exchanged for a bearer, fetching the session")
            Resource.Success(token)
        } catch (e: IOException) {
            Log.w(TAG, "$STAGE never reached the server: ${e.javaClass.simpleName}: ${e.message}")
            Resource.Error(CONNECTION_ERROR)
        } catch (e: HttpException) {
            Log.w(TAG, "$STAGE HTTP ${e.code()}", e)
            Resource.Error(SERVER_ERROR)
        } catch (e: Exception) {
            Log.e(TAG, "$STAGE failed", e)
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    private companion object {
        // Shared with the Credential Manager and session stages in :feature:auth, so
        // `adb logcat -s GoogleSignIn` follows one sign-in from end to end.
        const val TAG = "GoogleSignIn"
        const val STAGE = "[2/3 exchange]"
        const val HTTP_UNAUTHORIZED = 401
        // Better Auth's generic OAuth link error message for this specific case — self-registration
        // is disabled server-side, so no account exists yet for this identity.
        const val SIGNUP_DISABLED_MESSAGE = "signup disabled"
        // Inlined error strings, matching AuthRepositoryImpl (keeps :core:common free of a :data dep).
        const val EMPTY_RESPONSE = "Data tidak ditemukan"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
        const val ACCOUNT_NOT_LINKED =
            "Akun Google belum tertaut atau token tidak valid. Tautkan akun Google Anda di web " +
                "(Profil > Koneksi Akun Pribadi), lalu coba lagi."
        const val ACCOUNT_NOT_REGISTERED =
            "Akun ini belum terdaftar di sekolah. Hubungi pihak sekolah untuk mendaftarkan atau " +
                "menautkan akun Anda terlebih dahulu."
    }
}

private fun extractMessage(body: String?): String? {
    val envelope = ApiErrorEnvelope.parse(body)
    return envelope.errors.firstOrNull()?.display()
        ?: ApiError.withCode(envelope.message, envelope.code)
}

private fun httpErrorWithDetail(code: Int, detail: String?): String =
    ApiErrorEnvelope.messageFor(code, detail)
