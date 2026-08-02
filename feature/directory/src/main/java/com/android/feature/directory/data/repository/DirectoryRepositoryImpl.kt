package com.android.feature.directory.data.repository

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.data.mapper.directoryKindOf
import com.android.feature.directory.data.mapper.toDomain
import com.android.feature.directory.data.mapper.toPage
import com.android.feature.directory.data.mapper.toUserProfile
import com.android.feature.directory.data.remote.DirectoryApiService
import com.android.feature.directory.data.remote.dto.DirectoryProfileDetailDto
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.domain.repository.DirectoryRepository
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class DirectoryRepositoryImpl(
    private val api: DirectoryApiService,
    /** The shared Gson, used to read the untyped `profile` object off the detail endpoints. */
    private val gson: Gson,
) : DirectoryRepository {

    override fun getPeople(
        kind: DirectoryKind,
        page: Int,
        limit: Int,
        search: String?,
        gender: String?,
        employmentStatus: String?,
    ): Flow<Resource<DirectoryPage>> {
        val query = search?.takeIf { it.isNotBlank() }
        val genderFilter = gender?.takeIf { it.isNotBlank() }
        val statusFilter = employmentStatus?.takeIf { it.isNotBlank() }

        return when (kind) {
            DirectoryKind.STUDENT -> apiFlow(
                call = { api.getStudents(page = page, limit = limit, search = query, gender = genderFilter) },
                map = { body -> body.toPage(page, limit) { it.toDomain() } },
            )

            DirectoryKind.TEACHER -> apiFlow(
                call = {
                    api.getTeachers(
                        page = page,
                        limit = limit,
                        search = query,
                        gender = genderFilter,
                        employmentStatus = statusFilter,
                    )
                },
                map = { body -> body.toPage(page, limit) { it.toDomain() } },
            )

            DirectoryKind.STAFF -> apiFlow(
                call = {
                    api.getStaff(
                        page = page,
                        limit = limit,
                        search = query,
                        gender = genderFilter,
                        employmentStatus = statusFilter,
                    )
                },
                map = { body -> body.toPage(page, limit) { it.toDomain() } },
            )
        }
    }

    override fun getPersonDetail(
        kind: DirectoryKind,
        profileId: String,
        userId: String,
        withAccount: Boolean,
    ): Flow<Resource<DirectoryUserDetail>> = flow {
        emit(Resource.Loading())

        val base = runCatching {
            when (kind) {
                DirectoryKind.STUDENT -> api.getStudentDetail(profileId)
                DirectoryKind.TEACHER -> api.getTeacherDetail(profileId)
                DirectoryKind.STAFF -> api.getStaffDetail(profileId)
            }
        }.getOrElse { throwable ->
            emit(Resource.Error(messageForThrowable(throwable))); return@flow
        }

        if (!base.isSuccessful) {
            emit(Resource.Error(errorMessageFrom(base))); return@flow
        }
        val profileJson = base.body()?.result ?: run {
            emit(Resource.Error(ERR_EMPTY)); return@flow
        }

        val nested = gson.fromJson(profileJson, DirectoryProfileDetailDto::class.java)
        var detail = DirectoryUserDetail(
            kind = kind,
            profileId = profileJson.get("id")?.takeIf { !it.isJsonNull }?.asString ?: profileId,
            account = nested?.user.toDomain(fallbackId = userId),
            type = kind,
            profile = gson.toUserProfile(kind, profileJson),
            schoolClass = nested?.schoolClass.toDomain(),
            roles = emptyList(),
            rolesAvailable = false,
        )

        if (withAccount) {
            // Best effort: the account read is an enrichment, and a 403 from a permission the
            // session turned out not to hold must not cost the reader the whole screen.
            val account = runCatching { api.getUserDetail(userId) }.getOrNull()
            val accountBody = account?.takeIf { it.isSuccessful }?.body()?.result
            if (accountBody != null) {
                val accountKind = directoryKindOf(accountBody.type)
                detail = detail.copy(
                    account = accountBody.user.toDomain(fallbackId = userId),
                    type = accountKind,
                    // The account endpoint normalizes the profile (address GeoJSON rewritten,
                    // off-enum parent values coalesced); prefer it over the raw role-scoped row.
                    profile = accountBody.profile
                        ?.let { gson.toUserProfile(accountKind ?: kind, it) }
                        ?: detail.profile,
                    roles = accountBody.roles.orEmpty().mapNotNull { it.toDomain() },
                    rolesAvailable = true,
                )
            }
        }

        emit(Resource.Success(detail))
    }

    override fun updatePerson(
        userId: String,
        body: CurrentUserRequest,
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        val response = runCatching { api.updateUser(userId, body) }.getOrElse { throwable ->
            emit(Resource.Error(messageForThrowable(throwable))); return@flow
        }

        if (response.isSuccessful) {
            emit(Resource.Success(Unit)); return@flow
        }

        // A 409 on a duplicate NISN/NIPD/NIK and a 400 on a bad format arrive in the same envelope;
        // both are worth quoting verbatim rather than flattening into "data tidak valid", and the
        // per-field list lets the screen point at the offending input.
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        val fieldErrors = raw?.let(::parseFieldErrors).orEmpty()
        val message = raw?.let(::parseErrorDetail)?.takeIf { it.isNotBlank() }
            ?: httpError(response.code())
        emit(
            Resource.Error(
                message = message,
                isUnauthorized = response.code() == 401,
                fieldErrors = fieldErrors,
            ),
        )
    }

    // ---- helpers ----

    private fun <Dto, Domain> apiFlow(
        call: suspend () -> Response<Dto>,
        map: (Dto) -> Domain,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(Resource.Error(errorMessageFrom(response))); return@flow
            }
            val body = response.body() ?: run { emit(Resource.Error(ERR_EMPTY)); return@flow }
            emit(Resource.Success(map(body)))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    /**
     * Prefers the backend's own validation detail (`errors[].message`, falling back to the
     * envelope's top-level `message`) over a generic string, so a 400 surfaces exactly what was
     * wrong instead of a vague "terjadi kesalahan".
     */
    private fun errorMessageFrom(response: Response<*>): String {
        val detail = runCatching { response.errorBody()?.string() }.getOrNull()?.let(::parseErrorDetail)
        if (!detail.isNullOrBlank()) return detail
        return httpError(response.code())
    }

    private fun parseErrorDetail(rawJson: String): String? = try {
        val envelope = JSONObject(rawJson)
        val fieldMessages = envelope.optJSONArray("errors")?.let { errors ->
            (0 until errors.length()).mapNotNull { i ->
                errors.optJSONObject(i)?.optString("message")?.takeIf { it.isNotBlank() }
            }
        }.orEmpty()
        when {
            fieldMessages.isNotEmpty() -> fieldMessages.distinct().joinToString("\n")
            else -> envelope.optString("message").takeIf { it.isNotBlank() }
        }
    } catch (e: Exception) {
        null
    }

    /**
     * The same envelope read the other way: `errors[]` entries carry `{ code, message, field }`
     * where `field` is a dot path (`profile.father.nik`, `user.email`). Entries without both a
     * field and a message are dropped — they have nowhere to land and are already covered by the
     * banner [parseErrorDetail] builds.
     */
    private fun parseFieldErrors(rawJson: String): List<FieldError> = try {
        val errors = JSONObject(rawJson).optJSONArray("errors")
        (0 until (errors?.length() ?: 0)).mapNotNull { i ->
            val entry = errors?.optJSONObject(i) ?: return@mapNotNull null
            val field = entry.optString("field").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val message = entry.optString("message").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            FieldError(field = field, message = message)
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun messageForThrowable(throwable: Throwable): String = when (throwable) {
        is IOException -> ERR_CONNECTION
        is HttpException -> ERR_SERVER
        else -> throwable.message ?: ERR_UNEXPECTED
    }

    private fun httpError(code: Int): String = when (code) {
        400 -> "Data yang dikirim tidak valid"
        401 -> "Sesi telah berakhir, silakan login kembali"
        403 -> "Anda tidak memiliki akses"
        404 -> ERR_EMPTY
        in 500..599 -> ERR_SERVER
        else -> ERR_UNEXPECTED
    }

    private companion object {
        const val ERR_EMPTY = "Data tidak ditemukan"
        const val ERR_SERVER = "Terjadi kesalahan server"
        const val ERR_CONNECTION = "Masalah koneksi internet"
        const val ERR_UNEXPECTED = "Terjadi kesalahan tidak terduga"
    }
}
