package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GetManagedClubUseCase(
    private val repository: ExtracurricularRepository,
) {
    operator fun invoke(id: String): Flow<Resource<ExtracurricularDetail>> = flow {
        emit(Resource.Loading())
        emit(repository.getManagedClub(id))
    }
}

class ReviewMemberUseCase(
    private val repository: ExtracurricularRepository,
) {
    suspend operator fun invoke(
        clubId: String,
        memberId: String,
        approve: Boolean,
        note: String? = null,
    ): Resource<Unit> = repository.reviewMember(clubId, memberId, approve, note)
}

class UpdateMemberRoleUseCase(
    private val repository: ExtracurricularRepository,
) {
    suspend operator fun invoke(
        clubId: String,
        member: ExtracurricularMember,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> = repository.updateMemberRole(clubId, member, role, roleLabel)
}

class RemoveMemberUseCase(
    private val repository: ExtracurricularRepository,
) {
    suspend operator fun invoke(clubId: String, memberId: String): Resource<Unit> =
        repository.removeMember(clubId, memberId)
}

class AddExternalMemberUseCase(
    private val repository: ExtracurricularRepository,
) {
    suspend operator fun invoke(
        clubId: String,
        name: String,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> = repository.addExternalMember(clubId, name, role, roleLabel)
}

class UpdateClubUseCase(
    private val repository: ExtracurricularRepository,
) {
    suspend operator fun invoke(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit> = repository.updateClub(clubId, original, draft)
}

/** Presigned PUT into the staging prefix (expires after a day); saving the club makes the key permanent. */
class UploadExtracurricularImageUseCase(
    private val createPresignedUrl: CreatePresignedUrlUseCase,
    private val uploadClient: OkHttpClient,
) {
    suspend operator fun invoke(
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Resource<String> {
        if (bytes.size > MAX_IMAGE_BYTES) {
            return Resource.Error("Ukuran gambar maksimal 5 MB")
        }
        if (mimeType !in ALLOWED_MIME_TYPES) {
            return Resource.Error("Gunakan gambar JPG, PNG, atau WEBP")
        }

        var presigned: Presigned? = null
        var failure: String? = null
        createPresignedUrl(
            CreatePresigned(
                fileName = fileName,
                fileSize = bytes.size.toLong(),
                type = UPLOAD_TYPE,
                fileType = mimeType,
            )
        ).collect { result ->
            when (result) {
                is Resource.Success -> presigned = result.data
                is Resource.Error -> failure = result.message
                else -> Unit
            }
        }

        val target = presigned ?: return Resource.Error(failure ?: "Gagal menyiapkan unggahan")
        val url = target.uploadUrl?.takeIf { it.isNotBlank() }
            ?: return Resource.Error("Gagal menyiapkan unggahan")
        // The staging key, not the preview URL: the server promotes the upload by it on save.
        val key = target.key?.takeIf { it.isNotBlank() }
            ?: return Resource.Error("Gagal menyiapkan unggahan")

        val uploaded = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .put(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                    .addHeader("Content-Type", mimeType)
                    .build()
                uploadClient.newCall(request).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }

        return if (uploaded) Resource.Success(key) else Resource.Error("Gagal mengunggah gambar")
    }

    private companion object {
        const val UPLOAD_TYPE = "EXTRACURRICULAR"
        const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
        val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}
