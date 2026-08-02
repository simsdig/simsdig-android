package com.android.core.common.user.location

import com.android.core.common.Resource
import com.android.core.common.user.model.LocationItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetProvincesUseCase(private val repository: LocationRepository) {
    operator fun invoke(): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getProvinces())
    }
}

class GetRegenciesUseCase(private val repository: LocationRepository) {
    operator fun invoke(provinceCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getRegencies(provinceCode))
    }
}

class GetDistrictsUseCase(private val repository: LocationRepository) {
    operator fun invoke(regencyCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getDistricts(regencyCode))
    }
}

class GetVillagesUseCase(private val repository: LocationRepository) {
    operator fun invoke(districtCode: String): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getVillages(districtCode))
    }
}

class GetCountriesUseCase(private val repository: LocationRepository) {
    operator fun invoke(): Flow<Resource<List<LocationItem>>> = flow {
        emit(Resource.Loading())
        emit(repository.getCountries())
    }
}
