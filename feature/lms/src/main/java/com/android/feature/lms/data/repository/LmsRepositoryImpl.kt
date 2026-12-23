package com.android.feature.lms.data.repository

import android.util.Log
import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.assessment.data.toDomainOrNull
import com.android.core.assessment.location.AssessmentLocation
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
import com.android.feature.lms.data.remote.dto.AssignmentRosterEntryDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAnswerSaveDto
import com.android.feature.lms.data.remote.dto.QuizAttemptLocationRequestDto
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
import kotlinx.coroutines.flow.map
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
    private val currentUserId: suspend () -> String? = { null },
    // Null when the phone cannot keep one: an id that changes would lock the student out of their own attempt.
    private val deviceId: suspend () -> String? = { null },
    // Null when none could be had. Asked only for a start of a quiz that enforces integrity (SG-735).
    private val integrityToken: suspend (requestHashSource: String) -> String? = { null },
    // Null when the phone has no fix. Asked only for a start of a quiz that requires a position (SG-733).
    private val startLocation: suspend (refreshMock: Boolean) -> AssessmentLocation? = { null },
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

    // No single-material GET (/materials/{id} is PATCH/DELETE only): the list is the only source.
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

    // `mySubmission` has no feedback or attachments, so the full row is merged in; that read is
    // best-effort and the screen still renders from the summary if it fails. A group assignment
    // reads it even before anybody started, because only the roster row names the caller's group.
    override fun getAssignmentDetail(assignmentId: String): Flow<Resource<AssignmentDetail>> = flow {
        emit(Resource.Loading())
        try {
            val response = api.getAssignmentDetail(assignmentId)
            if (!response.isSuccessful) {
                emit(failure(response, ASSIGNMENT_NOT_FOUND)); return@flow
            }
            val detail = response.body()?.result?.toDomain()
                ?: run { emit(Resource.Error(ERR_PARSE)); return@flow }

            val row = if (detail.submission != null || detail.isGroupAssignment) {
                fetchOwnRosterRow(assignmentId, detail.submission?.id)
            } else {
                null
            }
            emit(
                Resource.Success(
                    detail.copy(
                        submission = row?.submission?.toDomain() ?: detail.submission,
                        group = row?.group?.toDomain(),
                        hasOwnRosterRow = row != null,
                    ),
                ),
            )
        } catch (e: IOException) {
            emit(Resource.Error(ERR_CONNECTION))
        } catch (e: HttpException) {
            emit(Resource.Error(ERR_SERVER))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ERR_UNEXPECTED))
        }
    }

    private suspend fun fetchOwnRosterRow(assignmentId: String, submissionId: String?): AssignmentRosterEntryDto? =
        try {
            val response = api.getAssignmentSubmissions(assignmentId)
            if (!response.isSuccessful) {
                Log.w(TAG, "submissions read failed code=${response.code()} — falling back to mySubmission")
                null
            } else {
                val rows = response.body()?.result.orEmpty()
                rows.firstOrNull { submissionId != null && it.submission?.id == submissionId } ?: rows.singleOrNull()
            }
        } catch (e: Exception) {
            Log.w(TAG, "submissions read threw — falling back to mySubmission", e)
            null
        }

    override suspend fun createSubmissionDraft(assignmentId: String): Resource<Submission> =
        submissionCall("createSubmission", ERR_SUBMIT) {
            // The explicit empty body is required: the endpoint declares an application/json requestBody.
            api.createSubmission(assignmentId, CreateSubmissionRequestDto())
        }

    override suspend fun saveSubmissionText(submissionId: String, textHtml: String): Resource<Submission> =
        submissionCall("saveText", ERR_SAVE_TEXT) {
            api.updateSubmission(submissionId, UpdateSubmissionRequestDto(textContent = textHtml))
        }

    override suspend fun addSubmissionFile(submissionId: String, file: UploadFile): Resource<LmsAttachment> =
        try {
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

                !uploadToStorage(presigned.uploadUrl!!, file) -> Resource.Error("$ERR_UPLOAD (storage)")

                else -> {
                    val body = AddAttachmentRequestDto.file(
                        // Staged route (CR-485): sent as-is so the server can promote it, never
                        // wrapped with Constant.getAssetUrl.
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

    override fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>> =
        apiFlow({ api.getCourseQuizzes(courseId) }) { body -> body.result?.mapNotNull { it.toDomainOrNull() }.orEmpty() }

    override fun getQuizDetail(quizId: String): Flow<Resource<Quiz>> =
        apiObjectFlow(
            call = { api.getQuizDetail(quizId) },
            require = { it.result?.toDomainOrNull() },
            notFound = QUIZ_NOT_FOUND,
        )

    override fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>> =
        apiFlow({ api.getQuizAttempts(quizId) }, QUIZ_NOT_FOUND) { body ->
            body.result?.mapNotNull { it.toDomainOrNull() }.orEmpty().sortedBy { it.attemptNumber }
        }

    // Read first: `POST /attempts` answers 409 while an attempt is IN_PROGRESS, so an unconditional
    // POST would turn a resume into an error. Only a new start carries the passcode (SG-253).
    override fun startOrResumeQuizAttempt(
        quizId: String,
        passcode: String?,
        reopenLast: Boolean,
        resumeOnly: Boolean,
    ): Flow<Resource<QuizAttemptDetail>> = flow {
        emit(Resource.Loading())
        try {
            val quizResponse = api.getQuizDetail(quizId)
            if (!quizResponse.isSuccessful) {
                emit(failure(quizResponse, QUIZ_NOT_FOUND)); return@flow
            }
            val quiz = quizResponse.body()?.result?.toDomainOrNull()
            val live = quiz?.myLastAttempt?.takeIf { it.status == QuizAttemptStatus.IN_PROGRESS }
            // On a group quiz it can be a teammate's live attempt, which the server opens to its
            // starter only and which blocks a new start with 409 E-370032.
            if (live != null && !live.isStartedBy(currentUserId())) {
                emit(Resource.Error(teammateWorking(live.startedByName))); return@flow
            }
            val resumeId = live?.id ?: quiz?.myLastAttempt?.id?.takeIf { reopenLast }
            if (resumeId == null && resumeOnly) {
                emit(Resource.Error(LmsErrors.NO_OPEN_ATTEMPT, code = LmsErrors.QUIZ_ATTEMPT_NOT_FOUND_CODE))
                return@flow
            }

            val boundDevice = if (quiz?.singleDevice == true) {
                deviceId() ?: run { emit(Resource.Error(LmsErrors.DEVICE_ID_UNAVAILABLE)); return@flow }
            } else {
                null
            }

            val response = if (resumeId != null) {
                api.getQuizAttempt(resumeId, boundDevice)
            } else {
                // After the device id, so a phone that cannot keep one is told without a GPS wait. The quiz was just
                // read, so this holds even when the setting went on after the screen loaded it.
                val location = if (quiz?.requireLocation == true) {
                    val fix = startLocation(quiz.refusesFakeLocation) ?: run {
                        emit(Resource.Error(LmsErrors.LOCATION_UNAVAILABLE, code = LmsErrors.QUIZ_LOCATION_REQUIRED_CODE))
                        return@flow
                    }
                    if (fix.isMock && quiz.refusesFakeLocation) {
                        emit(Resource.Error(LmsErrors.FAKE_LOCATION))
                        return@flow
                    }
                    fix
                } else {
                    null
                }
                sendQuizStart(
                    quizId,
                    withToken = quiz?.enforceIntegrity == true,
                    QuizStartRequestDto(
                        passcode = passcode,
                        deviceId = boundDevice,
                        latitude = location?.latitude,
                        longitude = location?.longitude,
                    ),
                )
            }
            if (!response.isSuccessful) {
                // A resume that 404s with E-370005 lost its attempt, not the quiz: only QUIZ_NOT_FOUND hides it.
                // Only the envelope message tells "belum dibuka" from "batas percobaan habis" (both 400/409).
                val raw = runCatching { response.errorBody()?.string() }.getOrNull()
                emit(
                    unavailable(response.code(), raw, QUIZ_NOT_FOUND)
                        ?: stepFailure("quiz/start", response.code(), raw, ERR_QUIZ_START),
                )
                return@flow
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

    // Opened by its own id the quiz's switch is not known yet, so the phone is always named: a locked attempt the
    // teacher just reopened is live and bound again, and Core ignores the id on every other attempt.
    override fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>> {
        var isNamed = true
        return apiObjectFlow(
            call = { api.getQuizAttempt(attemptId, deviceId().also { isNamed = it != null }) },
            require = { it.result?.toDomainOrNull() },
            notFound = QUIZ_NOT_FOUND,
        ).map {
            // Refused for want of an id, not for another device: a release by the teacher would not help.
            val isUnnamed = !isNamed && it is Resource.Error && LmsErrors.isDeviceRefusal(it.code)
            if (isUnnamed) Resource.Error(LmsErrors.DEVICE_ID_UNAVAILABLE) else it
        }
    }

    override suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
        singleDevice: Boolean,
    ): Resource<Set<String>> {
        if (answers.isEmpty()) return Resource.Success(emptySet())
        return try {
            val phoneId = deviceId()
            if (singleDevice && phoneId == null) return Resource.Error(LmsErrors.DEVICE_ID_UNAVAILABLE)
            val body = QuizAutosaveRequestDto(
                answers = answers.map { (questionId, response) ->
                    QuizAnswerSaveDto(
                        quizQuestionId = questionId,
                        response = QuestionMappers.toAnswerResponseDto(response),
                        isFlagged = questionId in flagged,
                    )
                },
            )
            val response = api.saveQuizAnswers(attemptId, body, phoneId)
            // A 204 has no body and refused nothing.
            if (response.isSuccessful) Resource.Success(response.body()?.result?.refusedQuestionIds.orEmpty().toSet())
            else stepFailure("quiz/autosave", response.code(), response.errorBody()?.string(), ERR_QUIZ_SAVE)
        } catch (e: IOException) {
            Resource.Error(ERR_CONNECTION)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ERR_UNEXPECTED)
        }
    }

    override fun submitQuizAttempt(
        attemptId: String,
        singleDevice: Boolean,
    ): Flow<Resource<QuizAttemptDetail>> = flow {
        emit(Resource.Loading())
        try {
            val phoneId = deviceId()
            if (singleDevice && phoneId == null) {
                emit(Resource.Error(LmsErrors.DEVICE_ID_UNAVAILABLE)); return@flow
            }
            val response = api.submitQuizAttempt(attemptId, phoneId)
            if (!response.isSuccessful) {
                val raw = response.errorBody()?.string()
                emit(stepFailure("quiz/submit", response.code(), raw, ERR_QUIZ_SUBMIT)); return@flow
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

    // Sent even without an id: held back here, a back-out would keep the student on the screen for good.
    override suspend fun reportQuizAppSwitch(attemptId: String, reportId: String): Resource<AppSwitchResult> = try {
        val response = api.reportQuizAppSwitch(attemptId, AppSwitchReportBody(reportId), deviceId())
        if (response.isSuccessful) {
            response.body()?.result?.toDomainOrNull()?.let { Resource.Success(it) } ?: Resource.Error(ERR_PARSE)
        } else {
            val raw = response.errorBody()?.string()
            Resource.Error(
                stepError("quiz/app-switch", response.code(), raw, ERR_QUIZ_APP_SWITCH),
                isRefused = ApiErrorEnvelope.isRefusal(response.code(), raw),
            )
        }
    } catch (e: CancellationException) {
        // Sent from viewModelScope: a popped screen must stop the report, not turn it into an error.
        throw e
    } catch (e: IOException) {
        // Tells a back-out's failure on the student's line from one on Core's side (SG-273).
        Resource.Error(ERR_CONNECTION, isOffline = true)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ERR_UNEXPECTED)
    }

    // No retry: a stale position resent late is worse than the next report.
    override suspend fun reportQuizLocation(attemptId: String, latitude: Double, longitude: Double): Resource<Unit> = try {
        val response = api.reportQuizLocation(attemptId, QuizAttemptLocationRequestDto(latitude, longitude), deviceId())
        if (response.isSuccessful) Resource.Success(Unit) else Resource.Error(httpError(response))
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Resource.Error(ERR_CONNECTION)
    } catch (e: Exception) {
        Resource.Error(e.message ?: ERR_UNEXPECTED)
    }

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

    private fun <Dto, Domain> apiFlow(
        call: suspend () -> Response<Dto>,
        notFound: NotFound? = null,
        map: (Dto) -> Domain,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(failure(response, notFound)); return@flow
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

    private fun <Dto, Domain> apiObjectFlow(
        call: suspend () -> Response<Dto>,
        require: (Dto) -> Domain?,
        notFound: NotFound? = null,
    ): Flow<Resource<Domain>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                emit(failure(response, notFound)); return@flow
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

    private class NotFound(val code: String, val message: String)

    // The body is read once here, so the fallback builds the same message httpError(response) would.
    private fun <T> failure(response: Response<*>, notFound: NotFound?): Resource<T> {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        return unavailable(response.code(), raw, notFound)
            ?: quizRefusal(raw)
            ?: Resource.Error(ApiErrorEnvelope.parse(raw).displayMessage(httpError(response.code())))
    }

    // Scheduled classwork answers a student with the same 404 as an unknown id (SG-281). A 404 carrying
    // another code (a lost attempt, say) keeps its own message; one with no envelope is read as the item.
    private fun <T> unavailable(httpCode: Int, raw: String?, notFound: NotFound?): Resource.Error<T>? {
        if (notFound == null || httpCode != 404) return null
        val code = ApiErrorEnvelope.parse(raw).errors.firstOrNull()?.code
        if (code != null && !ApiErrorCode.matches(code, notFound.code)) return null
        Log.w(TAG, "classwork unavailable code=${code ?: "none"}")
        return Resource.Error(notFound.message, code = notFound.code)
    }

    // The token is single-use and goes stale, so it is asked for last. A null one is left out, and Core lets that
    // start through as unverified. One retry with a fresh token, as on an exam start (SG-350).
    private suspend fun sendQuizStart(
        quizId: String,
        withToken: Boolean,
        body: QuizStartRequestDto,
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>> {
        if (!withToken) return api.startQuizAttempt(quizId, body)
        val hashSource = "$quizId:${deviceId().orEmpty()}"
        val response = api.startQuizAttempt(quizId, body.copy(integrityToken = integrityToken(hashSource)))
        // Peeked: the caller still reads the body of any other refusal.
        val raw = response.errorBody()?.source()?.peek()?.readUtf8()
        val code = ApiErrorEnvelope.parse(raw).errors.firstOrNull()?.code
        if (!LmsErrors.isIntegrityTokenInvalid(code)) return response
        return api.startQuizAttempt(quizId, body.copy(integrityToken = integrityToken(hashSource)))
    }

    // The code goes along so the screen can stop on it: a retry of the same request is refused every time.
    private fun <T> quizRefusal(raw: String?): Resource.Error<T>? {
        val code = ApiErrorEnvelope.parse(raw).errors.firstOrNull()?.code
        return LmsErrors.quizRefusalMessage(code)?.let { Resource.Error(it, code = code) }
    }

    private fun <T> stepFailure(step: String, httpCode: Int, raw: String?, fallback: String): Resource.Error<T> {
        val traced = stepError(step, httpCode, raw, fallback)
        return quizRefusal(raw) ?: Resource.Error(traced)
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

    // `errors[0]` carries the specific code and message, so it wins over the top-level `message`.
    // A closed deadline becomes [LmsErrors.DEADLINE_CLOSED] so the screen can lock on it.
    private fun stepError(step: String, response: Response<*>, fallback: String): String =
        stepError(step, response.code(), response.errorBody()?.string(), fallback)

    private fun stepError(step: String, httpCode: Int, raw: String?, fallback: String): String {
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

    // The body is read so a 400 shows the server's reason and code, not a generic error (AND-95).
    private fun httpError(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        return ApiErrorEnvelope.parse(raw).displayMessage(httpError(response.code()))
    }

    private fun teammateWorking(name: String?): String =
        "Kuis ini sedang dikerjakan oleh ${name ?: "anggota kelompokmu"}. " +
            "Nilainya berlaku untuk seluruh kelompok setelah dikumpulkan."

    private fun httpError(code: Int): String = when (code) {
        401 -> "Sesi telah berakhir, silakan login kembali"
        403 -> "Anda tidak memiliki akses"
        404 -> ERR_EMPTY
        in 500..599 -> ERR_SERVER
        else -> ERR_UNEXPECTED
    }

    private companion object {
        val ASSIGNMENT_NOT_FOUND = NotFound(LmsErrors.ASSIGNMENT_NOT_FOUND_CODE, LmsErrors.ASSIGNMENT_UNAVAILABLE)
        val QUIZ_NOT_FOUND = NotFound(LmsErrors.QUIZ_NOT_FOUND_CODE, LmsErrors.QUIZ_UNAVAILABLE)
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
