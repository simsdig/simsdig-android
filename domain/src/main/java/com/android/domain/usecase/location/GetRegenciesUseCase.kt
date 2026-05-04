package com.android.domain.usecase.location

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.repository.LocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetRegenciesUseCase(private val repository: LocationRepository) {
    operator fun invoke(provinceCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getRegencies(provinceCode))
    }
}
