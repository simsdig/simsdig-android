package com.android.feature.cbt.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedValue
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
import retrofit2.HttpException
import java.io.IOException

class CbtRepositoryImpl(
    private val apiService: CbtApiService,
) : CbtRepository {

    // Short-lived cache so returning to the list right after leaving an exam doesn't refetch.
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
        // No retry: a mutating POST must not be blindly re-sent (would risk re-submitting a wrong
        // passcode, or hitting the device-binding guard repeatedly on a transient hiccup). AND-66
        // adds a third reason — the integrity token is single-use, so a resend would arrive with a
        // token whose verdicts Play Integrity has already cleared.
        return try {
            val response = apiService.startExamAttempt(
                examId = examId,
                body = ExamAttemptStartRequestDto(
                    passcode = passcode?.trim()?.takeIf { it.isNotEmpty() },
                    deviceId = deviceId,
                    latitude = latitude,
                    longitude = longitude,
                    integrityToken = integrityToken,
                    // Passed through as-is, empty list included: "[]" and "absent" mean different
                    // things to CR-539 (see the DTO).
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

            // The list's cached attempt summary is now stale (was null, or still IN_PROGRESS pre-resume).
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
            // Unlike attempt-start, the docs guarantee this upserts per examQuestionId and is safe to
            // resend, so a transient failure gets the same retry treatment as a GET.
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
        // No retry: submit isn't the safe upsert saveExamAnswers is. The duplicate-submit guard is
        // client-side (ViewModel) plus the server's own 400 on an attempt that's already closed.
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

            // The list's cached attempt summary is now stale (status/score just changed).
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

    override suspend fun reportAppSwitch(attemptId: String): Resource<ExamAppSwitchResult> {
        // No retry: unlike saveExamAnswers, each call increments a counter server-side, so
        // resending a timed-out request would over-report a single real app switch.
        return try {
            val response = apiService.reportAppSwitch(attemptId)

            if (!response.isSuccessful) {
                val message = CbtErrors.appSwitchErrorMessage(response.code(), response.errorBody()?.string())
                discardAttemptIdCacheIfUnreachable(message)
                return Resource.Error(message = message, isUnauthorized = response.code() == 401)
            }

            val body = response.body() ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)
            val result = ExamMappers.toAppSwitchResultOrNull(dto)
                ?: return Resource.Error(CbtErrors.UNEXPECTED_ERROR)

            Resource.Success(result)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun uploadCameraFrame(attemptId: String, jpegBytes: ByteArray): Resource<Unit> {
        // No retry: a stale frame resent late is worse than just letting the next ~15s tick post a
        // fresh one — same reasoning as reportAppSwitch, for a different (time-sensitivity) reason.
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
        // No retry: polled on its own short interval, so a transient miss self-heals next tick.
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
        // No retry: the client only records while its own poll says unmuted, so a 403 here is a
        // mute-state race, not a failure worth re-sending a stale chunk for.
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
        // No retry: periodic and self-healing like the mic/camera calls above — a stale position
        // resent late is worse than just waiting for the next 5-minute tick to report a fresh one.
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
        // No retry, same contract as reportAppSwitch: each call appends an evidence row, so
        // resending a timed-out request would double-count one real violation.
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
     * The one place the app keeps an attempt id across screens is the cached exam list, whose
     * `attempt` summary is what the list hands the detail screen and the runner. A terminal refusal
     * from any attempt-scoped call means that id will never resolve again — deleted by CR-646's
     * reset or by a roster removal (CR-650), or no longer this student's — so the cache is holding
     * an id that can only lead back into the same refusal. Drop it and let the next visit refetch.
     *
     * Keyed on the mapped message rather than the status code on purpose: the capture endpoints
     * answer a routine "not enabled" with 403, and throwing the list cache away every fifteen
     * seconds of a camera-off exam would leave the cache doing nothing at all.
     */
    private fun discardAttemptIdCacheIfUnreachable(message: String) {
        if (CbtErrors.isAttemptUnreachable(message)) cache.clear()
    }

    private companion object {
        const val MAX_PAGE_SIZE = 1000
        const val IMAGE_JPEG = "image/jpeg"
        const val AUDIO_WEBM = "audio/webm"

        /** CR-539 caps the violation `detail` at 200 chars and 400s past it — a package name never
         *  gets near that, but a joined debugging-switch list shouldn't cost an evidence row. */
        const val MAX_VIOLATION_DETAIL = 200
    }
}
