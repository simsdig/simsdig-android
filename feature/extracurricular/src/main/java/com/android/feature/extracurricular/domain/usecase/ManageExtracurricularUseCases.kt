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

/**
 * The advisor's writes. Grouped in one file rather than split one-per-class like the read use
 * cases: each is a single call, they are only ever used together by one screen, and the screen
 * refetches the club after every one of them, so none of them has a result worth naming.
 */

/** The club as its advisor sees it — the review queue included. */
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
    /** [note] is what the applicant will be told, and the server insists on one to reject. */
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
    /** [original] is the record the draft was built from; only the difference is sent. */
    suspend operator fun invoke(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit> = repository.updateClub(clubId, original, draft)
}

/**
 * Uploads one image and hands back the storage key the club record should carry.
 *
 * Two steps, and the app never touches the bucket's credentials: `POST api/presigned` names the
 * destination (`EXTRACURRICULAR`, public-read, 5 MB ceiling) and returns a one-shot URL, then the
 * bytes go straight there. The key lands in the staging prefix, which a lifecycle rule expires
 * after a day — saving the club is what makes it permanent, so an abandoned form cleans itself up.
 */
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
        // The staging key, not the preview URL: this is what the club record stores, and what the
        // server looks for when it promotes the upload on save.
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
