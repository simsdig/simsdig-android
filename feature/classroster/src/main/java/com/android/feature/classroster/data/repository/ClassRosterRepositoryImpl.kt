package com.android.feature.classroster.data.repository

import com.android.core.common.Resource
import com.android.feature.classroster.data.mapper.toDomain
import com.android.feature.classroster.data.remote.ClassRosterApiService
import com.android.feature.classroster.data.remote.dto.AssignStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.MoveStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.UnassignStudentsRequestDto
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import com.android.feature.classroster.domain.repository.ClassRosterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ClassRosterRepositoryImpl(
    private val api: ClassRosterApiService,
) : ClassRosterRepository {

    override fun getClasses(search: String?, academicYear: String?, grade: Int?): Flow<Resource<List<SchoolClass>>> =
        apiFlow({
            api.getClasses(search = search?.takeIf { it.isNotBlank() }, academicYear = academicYear, grade = grade)
        }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun getAcademicYears(): Flow<Resource<List<String>>> =
        apiFlow({ api.getAcademicYears() }) { body -> body.result.orEmpty() }

    override fun getClassDetail(classId: String): Flow<Resource<ClassDetail>> =
        apiObjectFlow(
            call = { api.getClassDetail(classId) },
            require = { it.result?.toDomain() },
        )

    override fun getAvailableStudents(classId: String, search: String?): Flow<Resource<List<AvailableStudent>>> =
        apiFlow({ api.getAvailableStudents(classId, search?.takeIf { it.isNotBlank() }) }) { body ->
            body.result?.map { it.toDomain() }.orEmpty()
        }

    override fun assignStudents(classId: String, studentIds: List<String>): Flow<Resource<Unit>> =
        apiObjectFlow(
            call = { api.assignStudents(classId, AssignStudentsRequestDto(studentIds)) },
            require = { Unit },
        )

    override fun moveStudents(classId: String, targetClassId: String, studentIds: List<String>): Flow<Resource<Int>> =
        apiObjectFlow(
            call = { api.moveStudents(classId, MoveStudentsRequestDto(targetClassId, studentIds)) },
            require = { it.result?.moved },
        )

    override fun unassignStudents(
        classId: String,
        studentIds: List<String>,
        studentStatus: UnassignStudentStatus?,
    ): Flow<Resource<Unit>> =
        apiObjectFlow(
            call = { api.unassignStudents(classId, UnassignStudentsRequestDto(studentIds, studentStatus?.name)) },
            require = { Unit },
        )

    // ---- helpers ----

    /** List/collection reads: map the whole envelope body to domain. */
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

    /** Object reads/mutations where a null mapped result is an error. */
    private fun <Dto, Domain> apiObjectFlow(
        call: suspend () -> Response<Dto>,
        require: (Dto) -> Domain?,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(Resource.Error(errorMessageFrom(response))); return@flow
            }
            val body = response.body() ?: run { emit(Resource.Error(ERR_EMPTY)); return@flow }
            val mapped = require(body) ?: run { emit(Resource.Error(ERR_PARSE)); return@flow }
            emit(Resource.Success(mapped))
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
     * wrong (e.g. "targetClassId sama dengan kelas asal") instead of a vague "terjadi kesalahan".
     */
    private fun errorMessageFrom(response: Response<*>): String {
        val detail = runCatching { response.errorBody()?.string() }.getOrNull()?.let(::parseErrorDetail)
        if (!detail.isNullOrBlank()) return detail
        return httpError(response.code())
    }

    private fun parseErrorDetail(rawJson: String): String? = try {
        val envelope = JSONObject(rawJson)
        // Each entry carries a human-readable `message`; field-less (envelope-level) errors use
        // field "_root" but still have a meaningful message, so no field filtering is needed.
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
        const val ERR_PARSE = "Gagal memproses data"
    }
}
