package com.android.domain.usecase.letter

import com.android.domain.model.currentuser.UserType
import com.android.domain.model.letter.LetterType
import com.android.domain.repository.UserRepository

class GetAvailableLetterTypesUseCase(
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(): List<LetterType> {
        val userType = userRepository.getUserType()

        return when (userType) {
            UserType.TEACHER -> listOf(
                LetterType.SURAT_TUGAS,
                LetterType.SURAT_IZIN_KELUAR,
                LetterType.SURAT_CUSTOM
            )
            UserType.STUDENT -> listOf(
                LetterType.SURAT_DISPENSASI,
                LetterType.SURAT_IZIN_KELUAR,
                LetterType.SURAT_KET_AKTIF,
                LetterType.SURAT_REKOMENDASI,
                LetterType.SURAT_CUSTOM
            )
            UserType.STAFF -> listOf(
                LetterType.SURAT_CUSTOM
            )
            else -> emptyList()
        }
    }
}