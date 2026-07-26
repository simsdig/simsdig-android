package com.android.core.common.user

import com.android.core.common.Resource
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class UploadImageUseCase(
    private val userRepository: UserRepository
) {
    operator fun invoke(imageBytes: ByteArray, filename: String = "profile_image.jpg"): Flow<Resource<UploadImage>> = flow {
        emit(Resource.Loading())

        val result = userRepository.uploadImage(imageBytes, filename)
        emit(result)
    }
}

