package com.android.data.repository

import android.util.Log
import com.android.data.mapper.AuthMapper
import com.android.data.source.remote.dto.request.SignOutRequest
import com.android.data.source.remote.retrofit.AuthApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
import com.android.domain.model.session.SessionResp
import com.android.domain.repository.AuthRepository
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
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            }

            val sessionDto = body.session
            if (sessionDto == null) {
                return Resource.Error(ErrorMessages.SESSION_DATA_MISSING)
            }

            val session = AuthMapper.toDomain(body)
            if (session.session?.token?.isBlank() ?: true) {
                return Resource.Error(ErrorMessages.SESSION_TOKEN_EMPTY)
            }

            Resource.Success(session)
        }  catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun signOut(success: Boolean): Resource<Boolean> {
        return try {
            val response = authApiService.signOut(
                SignOutRequest(success = success)
            )

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success == true) {
                Resource.Success(true)
            } else {
                Resource.Error(ErrorMessages.SIGN_OUT_FAILED)
            }
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
