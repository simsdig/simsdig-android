package com.android.feature.letter.domain.usecase

import com.android.feature.letter.domain.model.LetterType

// EXIT_PERMIT is discontinued (CR-907): the server rejects it on create.
class GetAvailableLetterTypesUseCase {
    operator fun invoke(): List<LetterType> = LetterType.entries - LetterType.EXIT_PERMIT
}
