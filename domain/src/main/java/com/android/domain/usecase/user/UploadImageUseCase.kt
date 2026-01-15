package com.android.domain.usecase.user

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.UploadImage
import com.android.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class UploadImageUseCase(
    private val userRepository: UserRepository
) {
    operator fun invoke(image: String, filename: String = "profile_image.jpg"): Flow<Resource<UploadImage>> = flow {
        emit(Resource.Loading())

        val result = userRepository.uploadImage(image, filename)
        emit(result)
    }
}

