package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow

/** The groups a Libur can target, for the "Berlaku untuk" checkboxes. */
class GetTargetGroupsUseCase(private val repository: CalendarRepository) {
    operator fun invoke(): Flow<Resource<List<TargetGroup>>> = repository.getTargetGroups()
}
