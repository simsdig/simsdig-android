package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

class UploadAudioChunkUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, webmBytes: ByteArray): Resource<Unit> =
        repository.uploadAudioChunk(attemptId, webmBytes)
}
