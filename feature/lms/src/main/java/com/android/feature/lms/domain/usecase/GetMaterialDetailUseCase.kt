package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetMaterialDetailUseCase(private val repository: LmsRepository) {
    operator fun invoke(courseId: String, materialId: String) =
        repository.getMaterialDetail(courseId, materialId)
}
