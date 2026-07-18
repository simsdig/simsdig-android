package com.android.feature.lms.data.repository

import com.android.core.common.Resource
import com.android.feature.lms.data.mapper.toDetail
import com.android.feature.lms.data.mapper.toDomain
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class LmsRepositoryImpl(
    private val api: LmsApiService,
    private val uploadClient: OkHttpClient,
) : LmsRepository {

    override fun getCourses(): Flow<Resource<List<Course>>> =
        apiFlow({ api.getCourses() }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun getCourseDetail(courseId: String): Flow<Resource<CourseDetail>> =
        apiObjectFlow(
            call = { api.getCourseDetail(courseId) },
            require = { it.result?.toDetail() },
        )

    override fun getCourseMaterials(courseId: String): Flow<Resource<List<Material>>> =
        apiFlow({ api.getCourseMaterials(courseId) }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    // No single-material GET exists on the backend (/materials/{id} is PATCH/DELETE only), so the
    // detail is sourced from the course materials list — the only endpoint that returns material content.
    override fun getMaterialDetail(courseId: String, materialId: String): Flow<Resource<MaterialDetail>> =
        apiObjectFlow(
            call = { api.getCourseMaterials(courseId) },
            require = { body -> body.result?.firstOrNull { it.id == materialId }?.toDetail() },
        )

    override fun markMaterialComplete(materialId: String): Flow<Resource<Unit>> =
        actionFlow { api.markMaterialComplete(materialId) }

    override fun getCourseAssignments(courseId: String): Flow<Resource<List<Assignment>>> =
        apiFlow({ api.getCourseAssignments(courseId) }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun getAssignmentDetail(assignmentId: String): Flow<Resource<AssignmentDetail>> =
        apiObjectFlow(
            call = { api.getAssignmentDetail(assignmentId) },
            require = { it.result?.toDomain() },
        )

    override fun submitAssignment(
        assignmentId: String,
        submissionId: String?,
        file: UploadFile,
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            // 1. Request a presigned URL.
            val presignedResp = api.createPresigned(
                PresignedRequestDto(
                    fileName = file.fileName,
                    fileSize = file.bytes.size.toLong(),
                    type = "SUBMISSION",
                    fileType = file.mimeType,
                    acl = "public-read",
                )
            )
            val presigned = presignedResp.body()?.result
            if (!presignedResp.isSuccessful || presigned?.uploadUrl.isNullOrEmpty()) {
                emit(Resource.Error(ERR_UPLOAD)); return@flow
            }

            // 2. PUT the bytes straight to storage using the auth-stripped upload client.
            val uploaded = uploadToStorage(presigned.uploadUrl!!, file)
            if (!uploaded) { emit(Resource.Error(ERR_UPLOAD)); return@flow }

            // 3. Ensure a submission exists.
            val subId = submissionId ?: run {
                val createResp = api.createSubmission(assignmentId)
                val created = createResp.body()?.result?.id
                if (!createResp.isSuccessful || created.isNullOrEmpty()) {
                    emit(Resource.Error(ERR_SUBMIT)); return@flow
                }
                created
            }

            // 4. Attach the uploaded file to the submission.
            val attachResp = api.addSubmissionAttachment(
                subId,
                AddAttachmentRequestDto(
                    fileUrl = presigned.fileUrl.orEmpty(),
                    fileName = file.fileName,
                    key = presigned.key,
                )
            )
            if (!attachResp.isSuccessful) { emit(Resource.Error(ERR_SUBMIT)); return@flow }

            // 5. Turn it in.
            val submitResp = api.submitSubmission(subId)
            if (!submitResp.isSuccessful) { emit(Resource.Error(ERR_SUBMIT)); return@flow }

            emit(Resource.Success(Unit))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    // ---- helpers ----

    private suspend fun uploadToStorage(url: String, file: UploadFile): Boolean =
        withContext(Dispatchers.IO) {
            val contentType = file.mimeType.ifEmpty { "application/octet-stream" }
            val body = file.bytes.toRequestBody(contentType.toMediaTypeOrNull())
            val request = Request.Builder()
                .url(url)
                .put(body)
                .addHeader("Content-Type", contentType)
                .addHeader("x-amz-acl", "public-read")
                .build()
            try {
                uploadClient.newCall(request).execute().use { it.isSuccessful }
            } catch (e: Exception) {
                false
            }
        }

    /** List/collection reads: map the whole envelope body to domain. */
    private fun <Dto, Domain> apiFlow(
        call: suspend () -> Response<Dto>,
        map: (Dto) -> Domain,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(Resource.Error(httpError(response.code()))); return@flow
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
                emit(Resource.Error(httpError(response.code()))); return@flow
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

    private fun actionFlow(call: suspend () -> Response<*>): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (response.isSuccessful) emit(Resource.Success(Unit))
            else emit(Resource.Error(httpError(response.code())))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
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
        const val ERR_UPLOAD = "Gagal mengunggah file"
        const val ERR_SUBMIT = "Gagal mengumpulkan tugas"
    }
}
