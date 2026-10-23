package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.session.remote.ChangePasswordApiService
import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import retrofit2.HttpException
import java.io.IOException

class ChangePasswordRepositoryImpl(
    private val apiService: ChangePasswordApiService
) : ChangePasswordRepository {

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit> {
        return try {
            val response = apiService.changePassword(
                ChangePasswordRequest(
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )
            )

            if (!response.isSuccessful) {
                val body = response.errorBody()?.string()
                return Resource.Error(ApiErrorEnvelope.messageFor(response.code(), body))
            }

            if (response.body()?.success == false) {
                return Resource.Error(CHANGE_FAILED)
            }

            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: UNEXPECTED_ERROR)
        }
    }

    private companion object {
        const val CHANGE_FAILED = "Gagal mengganti kata sandi"
        const val SERVER_ERROR = "Terjadi kesalahan server"
        const val CONNECTION_ERROR = "Masalah koneksi internet"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    }
}
