package com.android.core.common.oauth

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.oauth.remote.OAuthApiService
import com.android.core.common.oauth.remote.dto.TokenResponseDto
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class OAuthRepositoryImpl(
    private val apiService: OAuthApiService,
    private val now: () -> Long = System::currentTimeMillis,
) : OAuthRepository {

    /** One discovery document per school, kept for the life of the process. */
    private val cached = ConcurrentHashMap<String, OAuthEndpoints>()

    override suspend fun endpoints(baseUrl: String): Resource<OAuthEndpoints> {
        cached[baseUrl]?.let { return Resource.Success(it) }

        val school = baseUrl.toHttpUrlOrNull() ?: return Resource.Error(UNUSABLE_SCHOOL)
        val documentUrl = school.resolve(DISCOVERY_PATH)?.toString()
            ?: return Resource.Error(UNUSABLE_SCHOOL)

        return try {
            val response = apiService.discover(documentUrl)
            val document = response.body()

            if (!response.isSuccessful || document == null) {
                val body = runCatching { response.errorBody()?.string() }.getOrNull()
                Log.w(TAG, "discovery failed on $documentUrl -> ${response.code()}")
                return Resource.Error(ApiErrorEnvelope.messageFor(response.code(), body))
            }

            val authorization = document.authorizationEndpoint.on(school)
            val token = document.tokenEndpoint.on(school)

            if (authorization == null || token == null) {
                Log.w(TAG, "discovery document does not describe ${school.host}")
                return Resource.Error(UNUSABLE_DOCUMENT)
            }

            val endpoints = OAuthEndpoints(
                issuer = document.issuer.orEmpty(),
                authorizationEndpoint = authorization,
                tokenEndpoint = token,
                revocationEndpoint = document.revocationEndpoint.on(school),
            )
            cached[baseUrl] = endpoints
            Resource.Success(endpoints)
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: Exception) {
            Log.w(TAG, "discovery threw on $documentUrl", e)
            Resource.Error(UNUSABLE_DOCUMENT)
        }
    }

    override suspend fun exchangeCode(
        baseUrl: String,
        code: String,
        codeVerifier: String,
    ): Resource<OAuthTokens> {
        val resolved = endpoints(baseUrl)
        val endpoints = resolved.data ?: return Resource.Error(resolved.message ?: UNUSABLE_DOCUMENT)

        return try {
            val response = apiService.token(
                url = endpoints.tokenEndpoint,
                fields = mapOf(
                    "grant_type" to GRANT_AUTHORIZATION_CODE,
                    "client_id" to OAuthAuthorization.CLIENT_ID,
                    "code" to code,
                    "code_verifier" to codeVerifier,
                    "redirect_uri" to OAuthAuthorization.REDIRECT_URI,
                ),
            )

            val tokens = response.body()?.toTokens(now())
            if (response.isSuccessful && tokens != null) return Resource.Success(tokens)

            if (response.isSuccessful) {
                Log.w(TAG, "token endpoint answered 200 without a usable pair")
                return Resource.Error(INCOMPLETE_TOKENS)
            }

            val error = OAuthError.parse(runCatching { response.errorBody()?.string() }.getOrNull())
            Log.w(TAG, "code exchange refused: ${error.error} ${error.errorDescription.orEmpty()}")
            Resource.Error(exchangeMessage(error))
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: Exception) {
            Log.e(TAG, "code exchange threw", e)
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    override suspend fun refresh(baseUrl: String, refreshToken: String): RefreshOutcome {
        val endpoints = endpoints(baseUrl).data ?: return RefreshOutcome.Failed()

        return try {
            val response = apiService.token(
                url = endpoints.tokenEndpoint,
                fields = mapOf(
                    "grant_type" to GRANT_REFRESH_TOKEN,
                    "client_id" to OAuthAuthorization.CLIENT_ID,
                    "refresh_token" to refreshToken,
                ),
            )

            val tokens = response.body()?.toTokens(now())
            if (response.isSuccessful && tokens != null) return RefreshOutcome.Refreshed(tokens)

            if (response.isSuccessful) {
                Log.w(TAG, "refresh answered 200 without a usable pair")
                return RefreshOutcome.Failed()
            }

            val error = OAuthError.parse(runCatching { response.errorBody()?.string() }.getOrNull())
            Log.w(TAG, "refresh refused with ${response.code()}: ${error.error}")

            if (error.isTerminal) RefreshOutcome.Refused else RefreshOutcome.Failed()
        } catch (e: IOException) {
            RefreshOutcome.Failed(e)
        } catch (e: Exception) {
            Log.e(TAG, "refresh threw", e)
            RefreshOutcome.Failed(e)
        }
    }

    override suspend fun revoke(baseUrl: String, refreshToken: String) {
        val endpoint = endpoints(baseUrl).data?.revocationEndpoint
        if (endpoint == null) {
            Log.w(TAG, "no revocation endpoint for $baseUrl, clearing this device only")
            return
        }

        runCatching {
            apiService.revoke(
                url = endpoint,
                fields = mapOf(
                    "token" to refreshToken,
                    "token_type_hint" to "refresh_token",
                    "client_id" to OAuthAuthorization.CLIENT_ID,
                ),
            )
        }.onFailure { Log.w(TAG, "revocation did not reach $baseUrl", it) }
    }

    private fun String?.on(school: HttpUrl): String? {
        val url = this?.toHttpUrlOrNull() ?: return null
        val sameServer = url.scheme == school.scheme &&
            url.host == school.host &&
            url.port == school.port

        return if (sameServer) url.toString() else null
    }

    private fun TokenResponseDto.toTokens(nowMillis: Long): OAuthTokens? {
        val access = accessToken?.takeIf { it.isNotBlank() } ?: return null
        val refresh = refreshToken?.takeIf { it.isNotBlank() } ?: return null
        val lifetime = expiresIn?.takeIf { it > 0 } ?: return null

        return OAuthTokens.from(
            accessToken = access,
            refreshToken = refresh,
            expiresInSeconds = lifetime,
            nowMillis = nowMillis,
        )
    }

    private fun exchangeMessage(error: OAuthError): String = when (error.error) {
        "invalid_grant" -> EXPIRED_CODE
        else -> SIGN_IN_FAILED
    }

    private companion object {
        const val TAG = "OAuthRepository"

        const val DISCOVERY_PATH = "api/auth/.well-known/openid-configuration"

        const val GRANT_AUTHORIZATION_CODE = "authorization_code"
        const val GRANT_REFRESH_TOKEN = "refresh_token"

        const val UNUSABLE_SCHOOL = "Alamat sekolah tidak valid"
        const val UNUSABLE_DOCUMENT = "Sekolah ini belum bisa menerima proses masuk dari aplikasi"
        const val INCOMPLETE_TOKENS = "Server tidak mengembalikan sesi yang lengkap"
        const val EXPIRED_CODE = "Proses masuk sudah kedaluwarsa, silakan coba lagi"
        const val SIGN_IN_FAILED = "Gagal menyelesaikan proses masuk"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    }
}
