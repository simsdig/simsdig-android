package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Uploads one microphone chunk recorded while unmuted (AND-52). A plain suspend function, fired
 * silently by the runner's recording loop — never shows a loading spinner, and its failure is
 * never surfaced to the student.
 */
class UploadAudioChunkUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, webmBytes: ByteArray): Resource<Unit> =
        repository.uploadAudioChunk(attemptId, webmBytes)
}
