package com.android.feature.letter

import com.android.core.common.files.PickedFile
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.RequestCategory
import com.android.feature.letter.domain.model.request.RequestField
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.model.request.UploadRequirement
import com.android.feature.letter.domain.model.request.ValidityRule
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.ui.upload.AttachmentUploadResult
import com.android.feature.letter.ui.upload.AttachmentUploader
import com.android.feature.letter.ui.upload.UploadedFile

fun requestField(
    key: String,
    kind: FieldKind = FieldKind.TEXT,
    label: String = key,
    required: Boolean = true,
    maxLength: Int? = null,
    min: Long? = null,
    max: Long? = null,
    options: List<String> = emptyList(),
) = RequestField(
    key = key, label = label, kind = kind, required = required,
    maxLength = maxLength, min = min, max = max, options = options,
)

/** An undated type with a text and a number field and one required and one optional upload. */
fun goodConductType(
    id: String = "ltd-good-conduct",
    fastLane: Boolean = true,
    category: RequestCategory = RequestCategory.STUDENT,
) = RequestType(
    id = id,
    name = "Surat Keterangan Kelakuan Baik",
    category = category,
    description = "Untuk melamar beasiswa",
    legacyType = null,
    fastLane = fastLane,
    fulfillment = Fulfillment.LETTER,
    validityRule = ValidityRule.NONE,
    fields = listOf(
        requestField("purpose", label = "Tujuan Surat"),
        requestField("copies", FieldKind.NUMBER, label = "Jumlah Salinan", required = false, min = 1, max = 5),
    ),
    uploadRequirements = listOf(
        UploadRequirement("ktp", "KTP Orang Tua", required = true, description = "Foto yang jelas"),
        UploadRequirement("photo", "Pas Foto", required = false),
    ),
)

fun dispensationType() = RequestType(
    id = "ltd-dispensation",
    name = "Surat Dispensasi",
    category = RequestCategory.STUDENT,
    description = null,
    legacyType = LetterType.DISPENSATION,
    fastLane = false,
    fulfillment = Fulfillment.APPROVAL,
    validityRule = ValidityRule.NONE,
    fields = emptyList(),
    uploadRequirements = listOf(UploadRequirement("proof", "Bukti Kegiatan", required = true)),
)

/** A staff type of the REVIEW flow with no fields and no upload requirement, like Surat Tugas on staging. */
fun reviewType() = RequestType(
    id = "ltd-review",
    name = "Surat Lainnya",
    category = RequestCategory.STAFF,
    description = null,
    legacyType = LetterType.CUSTOM,
    fastLane = true,
    fulfillment = Fulfillment.REVIEW,
    validityRule = ValidityRule.NONE,
    fields = emptyList(),
    uploadRequirements = emptyList(),
)

fun alumniType() = goodConductType(id = "ltd-alumni", category = RequestCategory.ALUMNI, fastLane = false)
    .copy(name = "Legalisir Ijazah")

fun readFile(name: String, mime: String = "application/pdf", size: Int = 16) =
    PickedFile.Read(name, mime, ByteArray(size))

/** Answers an upload with a staged key that echoes the file name, so an assertion can tell the files apart. */
class FakeAttachmentUploader : AttachmentUploader {
    val uploaded = mutableListOf<PickedFile>()

    var answer: (PickedFile) -> AttachmentUploadResult = { picked ->
        val name = picked.name ?: "berkas"
        AttachmentUploadResult.Uploaded(
            UploadedFile(name, "letters/staged/$name", LetterAttachment.typeFromMimeType(picked.mimeType.orEmpty())),
        )
    }

    /** When set, an upload waits for it before answering. */
    var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun upload(picked: PickedFile): AttachmentUploadResult {
        uploaded += picked
        gate?.await()
        return answer(picked)
    }
}
