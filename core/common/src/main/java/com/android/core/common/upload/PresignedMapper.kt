package com.android.core.common.upload

import com.android.core.common.upload.remote.dto.PresignedRequest
import com.android.core.common.upload.remote.dto.PresignedResponse

internal object PresignedMapper {
    fun toRequest(createPresigned: CreatePresigned): PresignedRequest = PresignedRequest(
        fileName = createPresigned.fileName,
        fileSize = createPresigned.fileSize,
        type = createPresigned.type,
        fileType = createPresigned.fileType,
        acl = createPresigned.acl
    )

    fun toDomain(response: PresignedResponse): Presigned = Presigned(
        success = response.success,
        uploadUrl = response.result?.uploadUrl,
        fileUrl = response.result?.fileUrl,
        key = response.result?.key,
        message = response.message,
        errors = response.errors
    )
}
