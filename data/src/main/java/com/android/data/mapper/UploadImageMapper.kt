package com.android.data.mapper

import com.android.data.source.remote.dto.response.ProfileImageResponse
import com.android.domain.model.currentuser.UploadImage

object UploadImageMapper {
    fun toDomain(response: ProfileImageResponse): UploadImage? {
        return response.result?.let {
            UploadImage(
                uploadImage = it.image ?: ""
            )
        }
    }
}

