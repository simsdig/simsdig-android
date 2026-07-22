package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.repository.LmsRepository

class ReorderClassworkUseCase(private val repository: LmsRepository) {
    operator fun invoke(courseId: String, items: List<ReorderClassworkEntry>) = repository.reorderClasswork(courseId, items)
}
