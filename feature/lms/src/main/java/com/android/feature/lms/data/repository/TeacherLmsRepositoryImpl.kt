package com.android.feature.lms.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.lms.data.mapper.toDetail
import com.android.feature.lms.data.mapper.toDomain
import com.android.feature.lms.data.remote.TeacherLmsApiService
import com.android.feature.lms.data.remote.dto.CourseActionRequestDto
import com.android.feature.lms.data.remote.dto.UpdateCourseRequestDto
import com.android.feature.lms.domain.model.CourseLifecycleAction
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.ReportDownload
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.domain.model.TeacherCourseDetail
import com.android.feature.lms.domain.repository.TeacherLmsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class TeacherLmsRepositoryImpl(
    private val api: TeacherLmsApiService,
) : TeacherLmsRepository {

    override fun getCourses(): Flow<Resource<List<TeacherCourse>>> =
        apiFlow({ api.getCourses() }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun getCourseDetail(courseId: String): Flow<Resource<TeacherCourseDetail>> =
        apiObjectFlow(
            call = { api.getCourseDetail(courseId) },
            require = { it.result?.toDetail() },
        )

    override fun updateCourse(courseId: String, description: String?, coverImage: String?): Flow<Resource<TeacherCourseDetail>> =
        apiObjectFlow(
            call = { api.updateCourse(courseId, UpdateCourseRequestDto(description = description, coverImage = coverImage)) },
            require = { it.result?.toDetail() },
        )

    override fun performCourseAction(courseId: String, action: CourseLifecycleAction): Flow<Resource<TeacherCourseDetail>> =
        apiObjectFlow(
            call = { api.performCourseAction(courseId, CourseActionRequestDto(action = action.name)) },
            require = { it.result?.toDetail() },
        )

    override fun getCourseMembers(courseId: String): Flow<Resource<List<CourseMember>>> =
        apiFlow({ api.getCourseMembers(courseId) }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun getCourseProgress(courseId: String): Flow<Resource<CourseProgressReport>> =
        apiObjectFlow(
            call = { api.getCourseProgress(courseId) },
            require = { it.result?.toDomain() },
        )

    override fun getCourseGradebook(courseId: String): Flow<Resource<Gradebook>> =
        apiObjectFlow(
            call = { api.getCourseGradebook(courseId) },
            require = { it.result?.toDomain() },
        )

    override fun exportProgress(courseId: String, format: String): Flow<Resource<ReportDownload>> =
        exportFlow(fallbackName = "progres-$courseId", format = format) { api.exportProgress(courseId, format) }

    override fun exportGradebook(courseId: String, format: String): Flow<Resource<ReportDownload>> =
        exportFlow(fallbackName = "nilai-$courseId", format = format) { api.exportGradebook(courseId, format) }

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
                emit(Resource.Error(httpError(response))); return@flow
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

    /** Object reads where a null mapped result is an error (e.g. detail endpoints). */
    private fun <Dto, Domain> apiObjectFlow(
        call: suspend () -> Response<Dto>,
        require: (Dto) -> Domain?,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(Resource.Error(httpError(response))); return@flow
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

    /** Binary export reads: buffer the body, derive a filename, and degrade gracefully on 404. */
    private fun exportFlow(
        fallbackName: String,
        format: String,
        call: suspend () -> Response<ResponseBody>,
    ): Flow<Resource<ReportDownload>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                val message = if (response.code() == 404) ERR_EXPORT_UNAVAILABLE else httpError(response)
                emit(Resource.Error(message)); return@flow
            }
            val body = response.body() ?: run { emit(Resource.Error(ERR_EMPTY)); return@flow }
            val bytes = withContext(Dispatchers.IO) { body.byteStream().use { it.readBytes() } }
            val fileName = fileNameFrom(response) ?: "$fallbackName.$format"
            emit(Resource.Success(ReportDownload(bytes = bytes, fileName = fileName, mimeType = mimeTypeFor(format))))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    private fun fileNameFrom(response: Response<*>): String? {
        val header = response.headers()["Content-Disposition"] ?: return null
        return Regex("filename\\*?=\"?([^\";]+)\"?").find(header)
            ?.groupValues?.get(1)?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
    }

    private fun mimeTypeFor(format: String): String = when (format.lowercase()) {
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "csv" -> "text/csv"
        else -> "application/octet-stream"
    }

    /**
     * The refusal as the server explained it, with its registry code appended (AND-95). Reading the
     * body matters here: without it a 400 on a quiz or a submission reached the reader as a generic
     * "terjadi kesalahan" that named neither the reason nor the code to report.
     */
    private fun httpError(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        return ApiErrorEnvelope.parse(raw).displayMessage(httpError(response.code()))
    }

    private fun httpError(code: Int): String = when (code) {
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
        const val ERR_EXPORT_UNAVAILABLE = "Ekspor belum tersedia"
    }
}
