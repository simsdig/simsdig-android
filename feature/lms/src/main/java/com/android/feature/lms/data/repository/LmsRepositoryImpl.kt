package com.android.feature.lms.data.repository

import android.util.Log
import com.android.core.assessment.data.toDomainOrNull
import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.mapper.toDetail
import com.android.feature.lms.data.mapper.toDomain
import com.android.feature.lms.data.mapper.toDomainOrNull
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.mapper.toDto
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.data.remote.dto.QuizAnswerSaveDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
import com.android.feature.lms.data.remote.dto.QuizStartRequestDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkRequestDto
import com.android.feature.lms.data.remote.dto.UpdateSubmissionRequestDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.Topic
import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository
import kotlinx.coroutines.CancellationException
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

    override fun getCourseTopics(courseId: String): Flow<Resource<List<Topic>>> =
        apiFlow({ api.getCourseTopics(courseId) }) { body -> body.result?.map { it.toDomain() }.orEmpty() }

    override fun reorderClasswork(courseId: String, items: List<ReorderClassworkEntry>): Flow<Resource<Unit>> =
        actionFlow { api.reorderClasswork(courseId, ReorderClassworkRequestDto(items.map { it.toDto() })) }

    /**
     * The assignment plus the student's own submission. `assignment.mySubmission` is a summary
     * ({id,status,score,submittedAt}) with no feedback or attachments, so once a submission exists
     * this also reads `GET /assignments/{id}/submissions` — where a student gets exactly one row,
     * their own — and merges the full shape in. That read is best-effort: if it fails the screen
     * still renders from the summary rather than erroring out.
     */
    override fun getAssignmentDetail(assignmentId: String): Flow<Resource<AssignmentDetail>> = flow {
        emit(Resource.Loading())
        try {
            val response = api.getAssignmentDetail(assignmentId)
            if (!response.isSuccessful) {
                emit(Resource.Error(httpError(response))); return@flow
            }
            val detail = response.body()?.result?.toDomain()
                ?: run { emit(Resource.Error(ERR_PARSE)); return@flow }

            val full = detail.submission?.let { summary -> fetchOwnSubmission(assignmentId, summary.id) }
            emit(Resource.Success(if (full != null) detail.copy(submission = full) else detail))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    /** The caller's own roster row, matched by id (a student's list holds only that one entry). */
    private suspend fun fetchOwnSubmission(assignmentId: String, submissionId: String): Submission? =
        try {
            val response = api.getAssignmentSubmissions(assignmentId)
            if (!response.isSuccessful) {
                Log.w(TAG, "submissions read failed code=${response.code()} — falling back to mySubmission")
                null
            } else {
                val rows = response.body()?.result.orEmpty().mapNotNull { it.submission }
                (rows.firstOrNull { it.id == submissionId } ?: rows.singleOrNull())?.toDomain()
            }
        } catch (e: Exception) {
            Log.w(TAG, "submissions read threw — falling back to mySubmission", e)
            null
        }

    // ---- Submission write flow ----

    override suspend fun createSubmissionDraft(assignmentId: String): Resource<Submission> =
        submissionCall("createSubmission", ERR_SUBMIT) {
            // The endpoint is idempotent (it hands back an existing DRAFT), but it declares an
            // application/json requestBody — hence the explicit, empty body.
            api.createSubmission(assignmentId, CreateSubmissionRequestDto())
        }

    override suspend fun saveSubmissionText(submissionId: String, textHtml: String): Resource<Submission> =
        submissionCall("saveText", ERR_SAVE_TEXT) {
            api.updateSubmission(submissionId, UpdateSubmissionRequestDto(textContent = textHtml))
        }

    override suspend fun addSubmissionFile(submissionId: String, file: UploadFile): Resource<LmsAttachment> =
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
            when {
                !presignedResp.isSuccessful || presigned?.uploadUrl.isNullOrEmpty() ->
                    Resource.Error(stepError("presigned", presignedResp, ERR_UPLOAD))

                // 2. PUT the bytes straight to storage using the auth-stripped upload client.
                !uploadToStorage(presigned.uploadUrl!!, file) -> Resource.Error("$ERR_UPLOAD (storage)")

                else -> {
                    // 3. Attach the uploaded object to the submission.
                    val body = AddAttachmentRequestDto.file(
                        // Staged/authenticated route (CR-485), not a durable CDN URL — sent as-is so
                        // the server can promote it; do NOT wrap with Constant.getAssetUrl (that
                        // assumes a public CDN-relative path, which this no longer is).
                        fileUrl = presigned.previewUrl.orEmpty(),
                        fileName = file.fileName,
                        fileSize = file.bytes.size.toLong(),
                        mimeType = file.mimeType,
                    )
                    Log.d(TAG, "3/attach subId=$submissionId body=$body")
                    attachmentCall("attach/file") { api.addSubmissionAttachment(submissionId, body) }
                }
            }
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }

    override suspend fun addSubmissionLink(submissionId: String, linkUrl: String): Resource<LmsAttachment> =
        attachmentCall("attach/link") {
            api.addSubmissionAttachment(submissionId, AddAttachmentRequestDto.link(linkUrl))
        }

    override suspend fun removeSubmissionAttachment(attachmentId: String): Resource<Unit> =
        try {
            val response = api.deleteSubmissionAttachment(attachmentId)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(stepError("attach/remove", response, ERR_REMOVE_ATTACHMENT))
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }

    override suspend fun submitSubmission(submissionId: String): Resource<Submission> =
        submissionCall("submit", ERR_SUBMIT) { api.submitSubmission(submissionId) }

    override suspend fun unsubmitSubmission(submissionId: String): Resource<Submission> =
        submissionCall("unsubmit", ERR_UNSUBMIT) { api.unsubmitSubmission(submissionId) }

    /** One submission-shaped write: map the fresh server state back, or the envelope's own error. */
    private suspend fun submissionCall(
        step: String,
        fallback: String,
        call: suspend () -> Response<LmsObjectResponse<AssignmentSubmissionDto>>,
    ): Resource<Submission> = try {
        val response = call()
        val submission = response.body()?.result?.toDomain()
        when {
            !response.isSuccessful -> Resource.Error(stepError(step, response, fallback))
            submission == null -> Resource.Error(ERR_PARSE)
            else -> Resource.Success(submission)
        }
    } catch (e: IOException) {
        Resource.Error(ERR_CONNECTION)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ERR_UNEXPECTED)
    }

    private suspend fun attachmentCall(
        step: String,
        call: suspend () -> Response<LmsObjectResponse<AttachmentDto>>,
    ): Resource<LmsAttachment> = try {
        val response = call()
        val attachment = response.body()?.result?.toDomain()
        when {
            !response.isSuccessful -> Resource.Error(stepError(step, response, ERR_ADD_ATTACHMENT))
            attachment == null -> Resource.Error(ERR_PARSE)
            else -> Resource.Success(attachment)
        }
    } catch (e: IOException) {
        Resource.Error(ERR_CONNECTION)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ERR_UNEXPECTED)
    }

    // ---- Quiz (kuis) ----

    override fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>> =
        apiFlow({ api.getCourseQuizzes(courseId) }) { body -> body.result?.mapNotNull { it.toDomainOrNull() }.orEmpty() }

    override fun getQuizDetail(quizId: String): Flow<Resource<Quiz>> =
        apiObjectFlow(
            call = { api.getQuizDetail(quizId) },
            require = { it.result?.toDomainOrNull() },
        )

    override fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>> =
        apiFlow({ api.getQuizAttempts(quizId) }) { body ->
            // Oldest first: "Percobaan #1" reads top-down like the paper attempt log it replaces.
            body.result?.mapNotNull { it.toDomainOrNull() }.orEmpty().sortedBy { it.attemptNumber }
        }

    /**
     * Reading the quiz first is what makes reopening the screen safe: `POST /attempts` answers 409
     * once an attempt is IN_PROGRESS (and again once maxAttempts is spent), so an unconditional POST
     * would turn a resume into an error. Only when there is no open attempt is a new one started,
     * and only that start carries [passcode]: a resume never needs the code (SG-253).
     */
    override fun startOrResumeQuizAttempt(quizId: String, passcode: String?): Flow<Resource<QuizAttemptDetail>> = flow {
        emit(Resource.Loading())
        try {
            val quizResponse = api.getQuizDetail(quizId)
            if (!quizResponse.isSuccessful) {
                emit(Resource.Error(httpError(quizResponse))); return@flow
            }
            val lastAttempt = quizResponse.body()?.result?.toDomainOrNull()?.myLastAttempt

            val response = if (lastAttempt != null && lastAttempt.status == QuizAttemptStatus.IN_PROGRESS) {
                api.getQuizAttempt(lastAttempt.id)
            } else {
                api.startQuizAttempt(quizId, QuizStartRequestDto(passcode = passcode))
            }
            if (!response.isSuccessful) {
                // The envelope's own message is the only thing that distinguishes "belum dibuka"
                // from "batas percobaan habis" — both arrive as a plain 400/409.
                emit(Resource.Error(stepError("quiz/start", response, ERR_QUIZ_START))); return@flow
            }
            val detail = response.body()?.result?.toDomainOrNull()
                ?: run { emit(Resource.Error(ERR_PARSE)); return@flow }
            emit(Resource.Success(detail))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    override fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>> =
        apiObjectFlow(
            call = { api.getQuizAttempt(attemptId) },
            require = { it.result?.toDomainOrNull() },
        )

    override suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
    ): Resource<Unit> {
        if (answers.isEmpty()) return Resource.Success(Unit)
        return try {
            val body = QuizAutosaveRequestDto(
                answers = answers.map { (questionId, response) ->
                    QuizAnswerSaveDto(
                        quizQuestionId = questionId,
                        response = QuestionMappers.toAnswerResponseDto(response),
                        isFlagged = questionId in flagged,
                    )
                },
            )
            val response = api.saveQuizAnswers(attemptId, body)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(stepError("quiz/autosave", response, ERR_QUIZ_SAVE))
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }
    }

    override fun submitQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>> = flow {
        emit(Resource.Loading())
        try {
            val response = api.submitQuizAttempt(attemptId)
            if (!response.isSuccessful) {
                emit(Resource.Error(stepError("quiz/submit", response, ERR_QUIZ_SUBMIT))); return@flow
            }
            val detail = response.body()?.result?.toDomainOrNull()
                ?: run { emit(Resource.Error(ERR_PARSE)); return@flow }
            emit(Resource.Success(detail))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    override suspend fun reportQuizAppSwitch(attemptId: String): Resource<AppSwitchResult> = try {
        val response = api.reportQuizAppSwitch(attemptId)
        if (response.isSuccessful) {
            response.body()?.result?.toDomainOrNull()?.let { Resource.Success(it) } ?: Resource.Error(ERR_PARSE)
        } else {
            Resource.Error(stepError("quiz/app-switch", response, ERR_QUIZ_APP_SWITCH))
        }
    } catch (e: CancellationException) {
        // Sent from viewModelScope: a popped screen has to stop the report, not turn it into an error.
        throw e
    } catch (e: IOException) {
        Resource.Error(ERR_CONNECTION)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ERR_UNEXPECTED)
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

    private fun actionFlow(call: suspend () -> Response<*>): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (response.isSuccessful) emit(Resource.Success(Unit))
            else emit(Resource.Error(httpError(response)))
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    /**
     * Log the failed step (HTTP code + raw body) and build a user message. The envelope's
     * `errors[0]` is the specific one — it carries the stable `E-<dd><nnnn>` code (assignment
     * domain block is `E-16xxxx`) and the field-level message — so it wins over the generic
     * top-level `message`. The failing [step] and both codes are appended for triage. A closed
     * deadline reads as [LmsErrors.DEADLINE_CLOSED] instead, so the screen can lock on it.
     */
    private fun stepError(step: String, response: Response<*>, fallback: String): String {
        val httpCode = response.code()
        val raw = response.errorBody()?.string()
        Log.e(TAG, "$step FAILED code=$httpCode body=$raw")

        val envelope = ApiErrorEnvelope.parse(raw)
        val firstError = envelope.errors.firstOrNull()
        val errorCode = firstError?.code
        val serverMsg = if (ApiErrorCode.matches(errorCode, LmsErrors.DEADLINE_CLOSED_CODE)) {
            LmsErrors.DEADLINE_CLOSED
        } else {
            firstError?.message ?: envelope.message
        }

        if (errorCode != null) Log.e(TAG, "$step error code=$errorCode message=$serverMsg")
        val trace = listOfNotNull(step, errorCode, httpCode.toString()).joinToString(" ")
        return "${serverMsg ?: fallback} ($trace)"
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
        const val TAG = "LmsSubmit"
        const val ERR_EMPTY = "Data tidak ditemukan"
        const val ERR_SERVER = "Terjadi kesalahan server"
        const val ERR_CONNECTION = "Masalah koneksi internet"
        const val ERR_UNEXPECTED = "Terjadi kesalahan tidak terduga"
        const val ERR_PARSE = "Gagal memproses data"
        const val ERR_UPLOAD = "Gagal mengunggah file"
        const val ERR_SUBMIT = "Gagal mengumpulkan tugas"
        const val ERR_UNSUBMIT = "Gagal membatalkan pengumpulan"
        const val ERR_SAVE_TEXT = "Gagal menyimpan jawaban"
        const val ERR_ADD_ATTACHMENT = "Gagal menambah lampiran"
        const val ERR_REMOVE_ATTACHMENT = "Gagal menghapus lampiran"
        const val ERR_QUIZ_START = "Kuis tidak dapat dimulai"
        const val ERR_QUIZ_SAVE = "Gagal menyimpan jawaban"
        const val ERR_QUIZ_SUBMIT = "Gagal mengumpulkan kuis"
        const val ERR_QUIZ_APP_SWITCH = "Gagal mencatat keluar aplikasi"
    }
}
