package com.android.feature.cbt.data.repository

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedValue
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.cbt.data.mapper.ExamMappers
import com.android.feature.cbt.data.remote.CbtApiService
import com.android.feature.cbt.data.remote.dto.ExamAnswerDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptAutosaveRequestDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptLocationRequestDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptStartRequestDto
import com.android.feature.cbt.data.remote.dto.ExamIntegrityViolationRequestDto
import com.android.feature.cbt.domain.model.Exam
import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamIntegrityViolationResult
import com.android.feature.cbt.domain.repository.CbtRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

class CbtRepositoryImpl(
    private val apiService: CbtApiService,
) : CbtRepository {

    private val cache = SessionScopedValue<List<Exam>>(2 * 60 * 1000L) // 2 minutes

    override suspend fun getMyExams(forceRefresh: Boolean): Resource<List<Exam>> {
        if (!forceRefresh) {
            cache.get()?.let { return Resource.Success(it) }
        }

        return try {
            val response = retryWithBackoff { apiService.getMyExams(limit = MAX_PAGE_SIZE) }

            if (!response.isSuccessful) {
                return Resource.Error(
                    CbtErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val exams = ExamMappers.toDomainList(body.result)
            cache.put(exams)

            Resource.Success(exams)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun startExamAttempt(
        examId: String,
        passcode: String?,
        deviceId: String,
        latitude: Double?,
        longitude: Double?,
        integrityToken: String?,
        integritySignals: List<String>?,
    ): Resource<ExamAttemptStart> {
        return try {
            val response = apiService.startExamAttempt(
                examId = examId,
                body = ExamAttemptStartRequestDto(
                    passcode = passcode?.trim()?.takeIf { it.isNotEmpty() },
                    deviceId = deviceId,
                    latitude = latitude,
                    longitude = longitude,
                    integrityToken = integrityToken,
                    integritySignals = integritySignals,
                ),
            )

            if (!response.isSuccessful) {
                return Resource.Error(
                    message = CbtErrors.attemptStartMessage(response.code(), response.errorBody()?.string()),
                    isUnauthorized = response.code() == 401,
                )
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val attempt = ExamMappers.toAttemptStartOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            cache.clear()

            Resource.Success(attempt)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getExamAttempt(attemptId: String): Resource<ExamAttemptDetail> {
        return try {
            val response = retryWithBackoff { apiService.getExamAttempt(attemptId) }

            if (!response.isSuccessful) {
                val message = CbtErrors.examAttemptErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val detail = ExamMappers.toAttemptDetailOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            Resource.Success(detail)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getExamDetail(examId: String): Resource<ExamDetail> {
        return try {
            val response = retryWithBackoff { apiService.getExamDetail(examId) }

            if (!response.isSuccessful) {
                return Resource.Error(
                    CbtErrors.examDetailErrorMessage(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val detail = ExamMappers.toExamDetailOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            Resource.Success(detail)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun saveExamAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
    ): Resource<Unit> {
        if (answers.isEmpty()) return Resource.Success(Unit)

        return try {
            val response = retryWithBackoff {
                apiService.saveExamAnswers(
                    attemptId = attemptId,
                    body = ExamAttemptAutosaveRequestDto(
                        answers = answers.map { (questionId, answer) ->
                            ExamAnswerDto(
                                examQuestionId = questionId,
                                response = QuestionMappers.toAnswerResponseDto(answer),
                            )
                        },
                    ),
                )
            }

            if (!response.isSuccessful) {
                val message = CbtErrors.saveAnswersErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun submitExamAttempt(attemptId: String): Resource<ExamAttemptSubmitResult> {
        return try {
            val response = apiService.submitExamAttempt(attemptId)

            if (!response.isSuccessful) {
                val message = CbtErrors.submitErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val result = ExamMappers.toSubmitResultOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            cache.clear()

            Resource.Success(result)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun reportAppSwitch(attemptId: String, reportId: String): Resource<ExamAppSwitchResult> {
        return try {
            val response = apiService.reportAppSwitch(attemptId, AppSwitchReportBody(reportId))

            if (!response.isSuccessful) {
                val raw = response.errorBody()?.string()
                val message = CbtErrors.appSwitchErrorMessage(response.code(), raw)
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(
                    message = message,
                    isUnauthorized = response.code() == 401,
                    // A closed attempt is final wherever the exam reads it, a submit included, envelope or not.
                    isRefused = ApiErrorEnvelope.isRefusal(response.code(), raw) || CbtErrors.isAttemptClosed(message),
                )
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val result = ExamMappers.toAppSwitchResultOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            Resource.Success(result)
        } catch (e: CancellationException) {
            // Sent from viewModelScope: a popped screen must stop the report, not turn it into an error.
            throw e
        } catch (e: IOException) {
            // Tells a back-out's failure on the student's line from one on Core's side (SG-273).
            Resource.Error(CbtErrors.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun uploadCameraFrame(attemptId: String, jpegBytes: ByteArray): Resource<Unit> {
        return try {
            val response = apiService.uploadCameraFrame(
                attemptId = attemptId,
                body = jpegBytes.toRequestBody(IMAGE_JPEG.toMediaType()),
            )

            if (!response.isSuccessful) {
                val message = CbtErrors.cameraFrameErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMicrophoneState(attemptId: String): Resource<Boolean> {
        return try {
            val response = apiService.getMicrophoneState(attemptId)

            if (!response.isSuccessful) {
                val message = CbtErrors.microphoneStateErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            Resource.Success(ExamMappers.toMicrophoneUnmuted(dto))
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun uploadAudioChunk(attemptId: String, webmBytes: ByteArray): Resource<Unit> {
        return try {
            val response = apiService.uploadAudioChunk(
                attemptId = attemptId,
                body = webmBytes.toRequestBody(AUDIO_WEBM.toMediaType()),
            )

            if (!response.isSuccessful) {
                val message = CbtErrors.audioChunkErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun reportExamLocation(
        attemptId: String,
        latitude: Double,
        longitude: Double,
    ): Resource<Unit> {
        // No retry: a stale position resent late is worse than the next 5-minute tick.
        return try {
            val response = apiService.reportExamLocation(
                attemptId = attemptId,
                body = ExamAttemptLocationRequestDto(latitude = latitude, longitude = longitude),
            )

            if (!response.isSuccessful) {
                val message = CbtErrors.locationReportErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun reportIntegrityViolation(
        attemptId: String,
        reason: String,
        detail: String?,
    ): Resource<ExamIntegrityViolationResult> {
        return try {
            val response = apiService.reportIntegrityViolation(
                attemptId = attemptId,
                body = ExamIntegrityViolationRequestDto(
                    reason = reason,
                    detail = detail?.take(MAX_VIOLATION_DETAIL),
                ),
            )

            if (!response.isSuccessful) {
                val message = CbtErrors.integrityViolationErrorMessage(
                    response.code(),
                    response.errorBody()?.string(),
                )
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            Resource.Success(ExamMappers.toIntegrityViolationResult(dto))
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }


    /**
     * Drops the cached attempt id after a terminal refusal. Keyed on the mapped message, not status:
     * capture endpoints answer a routine 403 that must not clear the cache.
     */
    private fun discardAttemptIdCacheIfUnreachable(message: String) {
        if (CbtErrors.isAttemptUnreachable(message)) cache.clear()
    }

    private companion object {
        const val MAX_PAGE_SIZE = 1000
        const val IMAGE_JPEG = "image/jpeg"
        const val AUDIO_WEBM = "audio/webm"

        const val MAX_VIOLATION_DETAIL = 200
    }
}
