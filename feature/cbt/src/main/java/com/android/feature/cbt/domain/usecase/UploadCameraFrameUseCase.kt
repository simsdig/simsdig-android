package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

class UploadCameraFrameUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, jpegBytes: ByteArray): Resource<Unit> =
        repository.uploadCameraFrame(attemptId, jpegBytes)
}
