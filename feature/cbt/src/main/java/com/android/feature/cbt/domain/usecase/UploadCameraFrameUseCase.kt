package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Uploads one webcam proctoring frame (AND-52). A plain suspend function like
 * [ReportAppSwitchUseCase] — fired silently by the runner's ~15s capture loop, never shows a
 * loading spinner, and its failure is never surfaced to the student.
 */
class UploadCameraFrameUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, jpegBytes: ByteArray): Resource<Unit> =
        repository.uploadCameraFrame(attemptId, jpegBytes)
}
