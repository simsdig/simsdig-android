package com.android.core.common.user

import com.android.core.common.user.mapper.CurrentUserMapper
import com.android.core.common.user.mapper.UpdateCurrentUserMapper
import com.android.core.common.user.mapper.UploadImageMapper
import com.android.core.common.session.AuthPreferences
import com.android.core.common.user.remote.UserApiService
import com.android.core.common.Resource
import com.android.core.common.FieldError
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.delay
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

class UserRepositoryImpl(
    private val apiService: UserApiService,
    private val authPreferences: AuthPreferences
) : UserRepository {
    private companion object {
        const val TAG = "UserRepositoryImpl"
        // Inlined from :data's ErrorMessages so :core:common stays free of a :data dependency.
        const val PARSE_ERROR = "Gagal memproses data"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
        const val UPLOAD_FAILED = "Gagal mengunggah gambar"
        const val INVALID_FORMAT = "Format file tidak valid"
        const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
        const val ACCESS_DENIED = "Akses ditolak, silakan login kembali"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_TIMEOUT = "Koneksi timeout, coba lagi"
    }

    private var cachedUser: CurrentUser? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 5 * 60 * 1000L // 5 minutes

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        if (!forceRefresh && isCacheValid()) {
            Log.d(TAG, "getCurrentUser: returning cached user, type=${cachedUser?.type}")
            return Resource.Success(cachedUser!!)
        }

        return try {
            Log.d(TAG, "getCurrentUser: fetching from API (forceRefresh=$forceRefresh)")
            val response = retryWithBackoff { apiService.getCurrentUser() }

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

                    Log.d(TAG, "getCurrentUser: success, type=${currentUser.type}, saving to DataStore")
                    authPreferences.saveUserType(currentUser.type.name)

                    Resource.Success(currentUser)
                } else {
                    Log.w(TAG, "getCurrentUser: parse error, response.result=${response.result}")
                    Resource.Error(PARSE_ERROR)
                }
            } else {
                Log.w(TAG, "getCurrentUser: API returned success=false, msg=${response.message}")
                Resource.Error(response.message ?: UNEXPECTED_ERROR)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getCurrentUser: exception", e)
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> {
        return try {
            val requestDto = UpdateCurrentUserMapper.toRequest(request)
            val response = apiService.updateCurrentUser(requestDto)

            if (response.success == true) {
                val currentUser = CurrentUserMapper.toDomain(response)
                if (currentUser != null) {

                    cachedUser = currentUser
                    cacheTimestamp = System.currentTimeMillis()

                    Resource.Success(currentUser)
                } else {
                    Resource.Error(PARSE_ERROR)
                }
            } else {
                Resource.Error(response.message ?: UNEXPECTED_ERROR)
            }
        } catch (e: HttpException) {
            val raw = e.response()?.errorBody()?.string()
            Log.e(TAG, "updateCurrentUser FAILED code=${e.code()} body=$raw")
            val (message, fieldErrors) = parseBackendError(raw)
            Resource.Error(
                message = message ?: UNEXPECTED_ERROR,
                isUnauthorized = e.code() == 401,
                fieldErrors = fieldErrors
            )
        } catch (e: Exception) {
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    override suspend fun uploadImage(image: String, filename: String): Resource<UploadImage> {
        return try {
            val imageBytes = Base64.decode(image, Base64.DEFAULT)

            val requestBody = imageBytes.toRequestBody(
                contentType = "image/jpeg".toMediaTypeOrNull(),
                offset = 0,
                byteCount = imageBytes.size
            )

            val imagePart = MultipartBody.Part.createFormData(
                name = "image",
                filename = filename,
                body = requestBody
            )

            Log.d("UserRepositoryImpl", "Multipart created - Field: image, Filename: $filename")

            val response = apiService.uploadImage(imagePart)

            if (response.success == true) {
                val uploadImage = UploadImageMapper.toDomain(response)
                if (uploadImage != null) {
                    // Clear cache to force fresh data fetch with new image
                    cachedUser = null
                    cacheTimestamp = 0
                    Log.d("UserRepositoryImpl", "Image uploaded successfully, cache cleared")

                    Resource.Success(uploadImage)
                } else {
                    Resource.Error(PARSE_ERROR)
                }
            } else {
                val errorMsg = response.message ?: UPLOAD_FAILED
                Log.e("UserRepositoryImpl", "Upload failed: $errorMsg")
                Resource.Error(errorMsg)
            }
        } catch (e: Exception) {
            Log.e("UserRepositoryImpl", "Exception during image upload", e)
            val errorMessage = when {
                e.message?.contains("400") == true -> INVALID_FORMAT
                e.message?.contains("401") == true -> SESSION_EXPIRED
                e.message?.contains("403") == true -> ACCESS_DENIED
                e.message?.contains("500") == true -> SERVER_ERROR
                e.message?.contains("timeout") == true -> CONNECTION_TIMEOUT
                else -> e.message ?: UPLOAD_FAILED
            }
            Resource.Error(errorMessage)
        }
    }

    /**
     * The envelope's top-level `message` is a generic parse-failure string (e.g. "invalid
     * request parameters or request body"); the actual field(s) that failed live in `errors[]`
     * (`{code, field, message}`) as dot-paths (e.g. `profile.father.nik`). Parse all of them so
     * the caller can highlight the offending input, and prefer the first field message (already
     * user-facing Indonesian text) over the generic top-level one for display.
     */
    private fun parseBackendError(raw: String?): Pair<String?, List<FieldError>> {
        if (raw.isNullOrBlank()) return null to emptyList()
        return try {
            val json = JSONObject(raw)
            val topMessage = json.optString("message", "").ifBlank { null }
            val errorsArray = json.optJSONArray("errors")
            val fieldErrors = buildList {
                if (errorsArray != null) {
                    for (i in 0 until errorsArray.length()) {
                        val e = errorsArray.getJSONObject(i)
                        val field = e.optString("field", "")
                        val msg = e.optString("message", "")
                        if (field.isNotBlank() && msg.isNotBlank()) add(FieldError(field, msg))
                    }
                }
            }
            val message = fieldErrors.firstOrNull()?.message ?: topMessage
            message to fieldErrors
        } catch (parseEx: Exception) {
            null to emptyList()
        }
    }

    override fun clearCache() {
        cachedUser = null
        cacheTimestamp = 0
        Log.d("UserRepositoryImpl", "Cache cleared manually")
    }

    private fun isCacheValid(): Boolean {
        val isValid = cachedUser != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
        return isValid
    }

    override suspend fun getUserType(): UserType {
        val typeString = authPreferences.getUserType()
        val userType = UserType.fromString(typeString)
        Log.d(TAG, "getUserType: raw='$typeString' -> $userType")
        return userType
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

