package com.android.domain.usecase.location

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.repository.LocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetVillagesUseCase(private val repository: LocationRepository) {
    operator fun invoke(districtCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getVillages(districtCode))
    }
}
