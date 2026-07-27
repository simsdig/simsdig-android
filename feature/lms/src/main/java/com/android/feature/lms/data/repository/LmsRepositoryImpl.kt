package com.android.feature.lms.data.repository

import android.util.Log
import com.android.core.common.Resource
import com.android.feature.lms.data.mapper.toDetail
import com.android.feature.lms.data.mapper.toDomain
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.mapper.toDto
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkRequestDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.Topic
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
import org.json.JSONObject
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

    override fun getCourseTopics(courseId: String): Flow<Resource<List<Topic>>> =
        apiFlow({ api.getCourseTopics(courseId) }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun reorderClasswork(courseId: String, items: List<ReorderClassworkEntry>): Flow<Resource<Unit>> =
        actionFlow { api.reorderClasswork(courseId, ReorderClassworkRequestDto(items.map { it.toDto() })) }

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
                )
            )
            val presigned = presignedResp.body()?.result
            Log.d(TAG, "1/presigned code=${presignedResp.code()} previewUrl=${presigned?.previewUrl} key=${presigned?.key}")
            if (!presignedResp.isSuccessful || presigned?.uploadUrl.isNullOrEmpty()) {
                emit(Resource.Error(stepError("presigned", presignedResp, ERR_UPLOAD))); return@flow
            }

            // 2. PUT the bytes straight to storage using the auth-stripped upload client.
            val uploaded = uploadToStorage(presigned.uploadUrl!!, file)
            if (!uploaded) { emit(Resource.Error("$ERR_UPLOAD (storage)")); return@flow }

            // 3. Ensure a submission exists.
            val subId = submissionId ?: run {
                val createResp = api.createSubmission(assignmentId)
                val created = createResp.body()?.result?.id
                Log.d(TAG, "3/createSubmission code=${createResp.code()} id=$created")
                if (!createResp.isSuccessful || created.isNullOrEmpty()) {
                    emit(Resource.Error(stepError("createSubmission", createResp, ERR_SUBMIT))); return@flow
                }
                created
            }

            // 4. Attach the uploaded file to the submission.
            val attachBody = AddAttachmentRequestDto(
                kind = "FILE",
                // Staged/authenticated route (CR-485), not a durable CDN URL — sent as-is so the
                // server can promote it; do NOT wrap with Constant.getAssetUrl (that assumes a
                // public CDN-relative path, which this no longer is).
                fileUrl = presigned.previewUrl.orEmpty(),
                fileName = file.fileName,
                fileSize = file.bytes.size.toLong(),
                mimeType = file.mimeType,
            )
            Log.d(TAG, "4/attach subId=$subId body=$attachBody")
            val attachResp = api.addSubmissionAttachment(subId, attachBody)
            if (!attachResp.isSuccessful) { emit(Resource.Error(stepError("attach", attachResp, ERR_SUBMIT))); return@flow }

            // 5. Turn it in.
            val submitResp = api.submitSubmission(subId)
            Log.d(TAG, "5/submit subId=$subId code=${submitResp.code()}")
            if (!submitResp.isSuccessful) { emit(Resource.Error(stepError("submit", submitResp, ERR_SUBMIT))); return@flow }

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
                .build()
            try {
                uploadClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.e(TAG, "2/storage PUT FAILED code=${resp.code} body=${resp.body?.string()}")
                    }
                    resp.isSuccessful
                }
            } catch (e: Exception) {
                Log.e(TAG, "2/storage PUT exception", e)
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

    /**
     * Log the failed step (code + raw body) and build a user message: the backend envelope
     * `message` when present, else [fallback], tagged with the failing [step] for triage.
     */
    private fun stepError(step: String, response: Response<*>, fallback: String): String {
        val code = response.code()
        val raw = response.errorBody()?.string()
        Log.e(TAG, "$step FAILED code=$code body=$raw")
        val serverMsg = raw?.takeIf { it.isNotBlank() }?.let {
            try {
                JSONObject(it).optString("message", "").ifBlank { null }
            } catch (_: Exception) {
                null
            }
        }
        return "${serverMsg ?: fallback} ($step $code)"
    }

    private fun httpError(code: Int): String = when (code) {
        401 -> "Sesi telah berakhir, silakan login kembali"
        403 -> "Anda tidak memiliki akses"
        404 -> ERR_EMPTY
        in 500..599 -> ERR_SERVER
        else -> ERR_UNEXPECTED
    }

    private companion object {
        const val TAG = "LmsSubmit"
        const val ERR_EMPTY = "Data tidak ditemukan"
        const val ERR_SERVER = "Terjadi kesalahan server"
        const val ERR_CONNECTION = "Masalah koneksi internet"
        const val ERR_UNEXPECTED = "Terjadi kesalahan tidak terduga"
        const val ERR_PARSE = "Gagal memproses data"
        const val ERR_UPLOAD = "Gagal mengunggah file"
        const val ERR_SUBMIT = "Gagal mengumpulkan tugas"
    }
}
