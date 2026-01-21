package com.android.data.repository

import android.util.Log
import com.android.data.mapper.toDomain
import com.android.data.source.remote.dto.request.SignOutRequest
import com.android.data.source.remote.retrofit.AuthApiService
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
            val response = authApiService.getSession()

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body()
            if (body == null) {
                return Resource.Error("Response body is null")
            }

            val sessionDto = body.session
            if (sessionDto == null) {
                return Resource.Error("Session data is missing")
            }

            val session = body.toDomain()
            if (session.session?.token?.isBlank() ?: true) {
                return Resource.Error("Session token is empty")
            }

            Log.d("AuthRepositoryImpl", "Session data: $session")

            Resource.Success(session)
        }  catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }

    override suspend fun signOut(success: Boolean): Resource<Boolean> {
        return try {
            val response = authApiService.signOut(
                SignOutRequest(success = success)
            )

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error("HTTP Error: ${response.code()} - $msg")
            }

            val body = response.body() ?: return Resource.Error("Response body is null")

            if (body.success == true) {
                Resource.Success(true)
            } else {
                Resource.Error( "Sign out failed")
            }
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.message}")
        } catch (e: HttpException) {
            Resource.Error("HTTP Exception: ${e.message}")
        } catch (e: Exception) {
            Resource.Error("Unexpected Error: ${e.message}")
        }
    }
}