package com.android.feature.profile.data.repository

import com.android.core.common.Resource
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toDomainOrNull
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toHistory
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toLinkedAccounts
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toPasskeys
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toSessions
import com.android.feature.profile.data.remote.AccountSecurityApiService
import com.android.feature.profile.data.remote.dto.RenamePasskeyRequest
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.Response
import java.io.IOException

class AccountSecurityRepositoryImpl(
    private val apiService: AccountSecurityApiService,
) : AccountSecurityRepository {

    override fun getSessions(): Flow<Resource<List<ActiveSession>>> = flow {
        emit(Resource.Loading())
        emit(read(call = { apiService.getSessions() }) { body -> Resource.Success(body.result.toSessions()) })
    }

    override fun revokeSession(sessionId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(write(call = { apiService.revokeSession(sessionId) }) { Resource.Success(Unit) })
    }

    override fun revokeOtherSessions(): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(write(call = { apiService.revokeOtherSessions() }) { Resource.Success(Unit) })
    }

    override fun getPasskeys(): Flow<Resource<List<Passkey>?>> = flow {
        emit(Resource.Loading())
        emit(read(call = { apiService.getPasskeys() }, missingRoute = { null }) { body -> Resource.Success(body.result.toPasskeys()) })
    }

    override fun renamePasskey(passkeyId: String, name: String): Flow<Resource<Passkey?>> = flow {
        emit(Resource.Loading())
        emit(
            // A 2xx means the name was stored, so a row the app cannot read is still a success:
            // reporting it as a failure would keep the old name on screen over the new one.
            write(call = { apiService.renamePasskey(passkeyId, RenamePasskeyRequest(name = name)) }) { body ->
                Resource.Success(body?.result?.toDomainOrNull())
            },
        )
    }

    override fun deletePasskey(passkeyId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(write(call = { apiService.deletePasskey(passkeyId) }) { Resource.Success(Unit) })
    }

    override fun getLinkedAccounts(): Flow<Resource<List<LinkedAccount>?>> = flow {
        emit(Resource.Loading())
        emit(
            read(call = { apiService.getLinkedAccounts() }, missingRoute = { null }) { body ->
                Resource.Success(body.result.toLinkedAccounts())
            },
        )
    }

    override fun getLoginHistory(page: Int, limit: Int): Flow<Resource<LoginHistoryPage>> = flow {
        emit(Resource.Loading())
        emit(
            read(call = { apiService.getLoginHistory(page = page, limit = limit) }) { body ->
                val entries = body.result.toHistory()
                // Without a total the list cannot know whether more pages exist, so it takes what
                // it has as the whole history rather than asking for pages forever.
                Resource.Success(
                    LoginHistoryPage(
                        entries = entries,
                        total = body.meta?.total ?: entries.size,
                        fetched = body.result?.size ?: 0,
                    ),
                )
            },
        )
    }

    /**
     * A read: retried on a dropped connection, the refusal reported as the server explained it.
     * [missingRoute], when given, is the answer to a 404: a school whose server predates the route.
     */
    private suspend fun <Body : Any, T> read(
        call: suspend () -> Response<Body>,
        missingRoute: (() -> T)? = null,
        map: (Body) -> Resource<T>,
    ): Resource<T> = try {
        val response = retryWithBackoff { call() }
        val body = response.body()
        when {
            response.code() == HTTP_NOT_FOUND && missingRoute != null -> Resource.Success(missingRoute())
            !response.isSuccessful -> Resource.Error(errorMessage(response.code(), response.errorBody()?.string()))
            body == null -> Resource.Error(AccountSecurityErrors.EMPTY_RESPONSE)
            else -> map(body)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Resource.Error(AccountSecurityErrors.CONNECTION_ERROR, isOffline = true)
    } catch (e: Exception) {
        Resource.Error(e.message ?: AccountSecurityErrors.UNEXPECTED_ERROR)
    }

    /** A write: sent once, never retried, so a revoke that reached the server is not sent twice. */
    private suspend fun <Body, T> write(
        call: suspend () -> Response<Body>,
        map: (Body?) -> Resource<T>,
    ): Resource<T> = try {
        val response = call()
        if (response.isSuccessful) {
            map(response.body())
        } else {
            Resource.Error(errorMessage(response.code(), response.errorBody()?.string()))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Resource.Error(AccountSecurityErrors.CONNECTION_ERROR, isOffline = true)
    } catch (e: Exception) {
        Resource.Error(e.message ?: AccountSecurityErrors.UNEXPECTED_ERROR)
    }

    private fun errorMessage(httpCode: Int, raw: String?): String = AccountSecurityErrors.httpErrorWithDetail(httpCode, raw)

    private companion object {
        const val HTTP_NOT_FOUND = 404
    }
}
