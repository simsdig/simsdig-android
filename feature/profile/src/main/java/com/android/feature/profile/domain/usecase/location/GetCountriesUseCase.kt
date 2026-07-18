package com.android.feature.profile.domain.usecase.location

import com.android.core.common.Resource
import com.android.core.common.user.model.LocationItem
import com.android.feature.profile.domain.repository.LocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetCountriesUseCase(private val repository: LocationRepository) {
    operator fun invoke(): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getCountries())
    }
}
