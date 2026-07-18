package com.android.core.common.upload

import com.android.core.common.Resource

interface UploadRepository {
    suspend fun createPresignedUrl(reqPresigned: CreatePresigned): Resource<Presigned>
}
