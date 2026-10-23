package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow

class PreviewImpactUseCase(private val repository: CalendarRepository) {
    operator fun invoke(action: ImpactAction): Flow<Resource<CalendarImpact>> = repository.previewImpact(action)
}
