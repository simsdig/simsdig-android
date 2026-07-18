package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class MarkMaterialCompleteUseCase(private val repository: LmsRepository) {
    operator fun invoke(materialId: String) = repository.markMaterialComplete(materialId)
}
