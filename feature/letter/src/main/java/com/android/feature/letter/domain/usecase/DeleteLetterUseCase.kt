package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.repository.LetterRepository

/**
 * Permanently deletes a letter. The server also destroys the applicant's attachments and the
 * reviewer's result file, so the caller must confirm with the user first.
 */
class DeleteLetterUseCase(
    private val letterRepository: LetterRepository
) {
    suspend operator fun invoke(letterId: String): Resource<Unit> {
        return letterRepository.deleteLetter(letterId)
    }
}
