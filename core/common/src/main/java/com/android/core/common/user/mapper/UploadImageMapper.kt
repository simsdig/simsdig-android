package com.android.core.common.user.mapper

import com.android.core.common.user.remote.dto.response.ProfileImageResponse
import com.android.core.common.user.model.UploadImage

object UploadImageMapper {
    fun toDomain(response: ProfileImageResponse): UploadImage? {
        return response.result?.let {
            UploadImage(
                uploadImage = it.image ?: ""
            )
        }
    }
}

