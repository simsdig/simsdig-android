package com.android.domain.usecase.location

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.repository.LocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetDistrictsUseCase(private val repository: LocationRepository) {
    operator fun invoke(regencyCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getDistricts(regencyCode))
    }
}
