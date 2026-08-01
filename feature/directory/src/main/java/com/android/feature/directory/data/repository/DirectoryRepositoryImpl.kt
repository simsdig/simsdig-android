package com.android.feature.directory.data.repository

import com.android.core.common.Resource
import com.android.feature.directory.data.mapper.toDomain
import com.android.feature.directory.data.mapper.toPage
import com.android.feature.directory.data.remote.DirectoryApiService
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.repository.DirectoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class DirectoryRepositoryImpl(
    private val api: DirectoryApiService,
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
