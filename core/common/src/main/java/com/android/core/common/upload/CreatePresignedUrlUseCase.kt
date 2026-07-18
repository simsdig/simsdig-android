package com.android.core.common.upload

import com.android.core.common.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class CreatePresignedUrlUseCase(
    private val repository: UploadRepository
) {
    operator fun invoke(reqPresigned: CreatePresigned): Flow<Resource<Presigned>> = flow {
        emit(Resource.Loading())
        emit(repository.createPresignedUrl(reqPresigned))
    }
}
