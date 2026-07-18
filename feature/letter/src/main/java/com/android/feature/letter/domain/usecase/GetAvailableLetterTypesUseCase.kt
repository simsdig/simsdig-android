package com.android.feature.letter.domain.usecase

import com.android.core.common.user.model.UserType
import com.android.feature.letter.domain.model.LetterType
import com.android.core.common.user.UserRepository

class GetAvailableLetterTypesUseCase(
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(): List<LetterType> {
        var userType = userRepository.getUserType()
        if (userType == UserType.GENERAL) {
            runCatching { userRepository.getCurrentUser(forceRefresh = true) }
            userType = userRepository.getUserType()
        }

        return when (userType) {
            UserType.TEACHER -> listOf(
                LetterType.DUTY_ASSIGNMENT,
                LetterType.EXIT_PERMIT,
                LetterType.CUSTOM
            )
            UserType.STUDENT -> listOf(
                LetterType.DISPENSATION,
                LetterType.EXIT_PERMIT,
                LetterType.ACTIVE_STUDENT,
                LetterType.RECOMMENDATION,
                LetterType.CUSTOM
            )
            UserType.STAFF -> listOf(
                LetterType.DUTY_ASSIGNMENT,
                LetterType.EXIT_PERMIT,
                LetterType.CUSTOM
            )
            else -> emptyList()
        }
    }
}
