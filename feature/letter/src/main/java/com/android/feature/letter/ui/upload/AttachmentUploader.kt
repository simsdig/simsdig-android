package com.android.feature.letter.ui.upload

import com.android.core.common.files.PickedFile
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.util.DispositionImage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The server's ceiling on one letter upload. */
const val MAX_UPLOAD_BYTES: Int = DispositionImage.MAX_BYTES

/** A request carries at most this many files, requirements and extras together. */
const val MAX_LETTER_ATTACHMENTS = 10

/** Larger than the upload ceiling on purpose: a photo is read whole, then shrunk to 2 MiB. */
const val MAX_READ_BYTES: Long = 25L * 1024 * 1024

const val FILE_TOO_LARGE = "Ukuran file harus di bawah 2 MB"
const val FILE_UNREADABLE = "File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi."
const val FILE_UNSUPPORTED = "Format file tidak didukung."
const val IMAGE_TOO_LARGE = "Gambar tidak bisa dikecilkan sampai di bawah 2 MB"

private const val PDF_MIME = "application/pdf"
private val IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png")

/** A file the server now holds under a staged [key]. */
data class UploadedFile(
    val fileName: String,
    val key: String,
    /** `PHOTO` or `DOCUMENT`. */
    val type: String,
)

sealed interface AttachmentUploadResult {
    data class Uploaded(val file: UploadedFile) : AttachmentUploadResult
    data class Refused(val message: String) : AttachmentUploadResult
}

/** Checks, shrinks and uploads one picked or scanned file; a seam so view models can be tested without Android. */
fun interface AttachmentUploader {
    suspend fun upload(picked: PickedFile): AttachmentUploadResult
}

/**
 * An image over 2 MiB is re-encoded to fit; a PDF is never touched and is refused above 2 MiB. Only
 * pdf, jpeg and png are accepted.
 */
class LetterAttachmentUploader(
    private val uploader: LetterFileUploader,
    private val work: CoroutineDispatcher,
    // Android's bitmap codecs are out of reach on the JVM, so the tests swap this one.
    private val compressImage: (ByteArray) -> ByteArray? = DispositionImage::compress,
) : AttachmentUploader {

    override suspend fun upload(picked: PickedFile): AttachmentUploadResult {
        val read = when (picked) {
            is PickedFile.Unreadable -> return AttachmentUploadResult.Refused(FILE_UNREADABLE)
            is PickedFile.TooLarge -> return AttachmentUploadResult.Refused(
                if (picked.mimeType == PDF_MIME) FILE_TOO_LARGE else "Ukuran file terlalu besar",
            )
            is PickedFile.Read -> picked
        }
        val mime = read.mimeType.orEmpty()
        return when {
            mime == PDF_MIME -> {
                if (read.bytes.size > MAX_UPLOAD_BYTES) return AttachmentUploadResult.Refused(FILE_TOO_LARGE)
                send(read.bytes, read.name?.takeIf { it.isNotBlank() } ?: "dokumen.pdf", PDF_MIME)
            }
            mime in IMAGE_MIMES -> {
                var bytes = read.bytes
                var name = read.name?.takeIf { it.isNotBlank() } ?: "foto.jpg"
                var type = if (mime == "image/png") "image/png" else "image/jpeg"
                if (bytes.size > MAX_UPLOAD_BYTES) {
                    bytes = withContext(work) { compressImage(bytes) }
                        ?: return AttachmentUploadResult.Refused(IMAGE_TOO_LARGE)
                    // A re-encoded picture is a JPEG whatever it was, and its name should say so.
                    type = "image/jpeg"
                    name = name.substringBeforeLast('.', name) + ".jpg"
                }
                send(bytes, name, type)
            }
            else -> AttachmentUploadResult.Refused(FILE_UNSUPPORTED)
        }
    }

    private suspend fun send(bytes: ByteArray, name: String, mime: String): AttachmentUploadResult =
        when (val result = uploader.upload(bytes, name, mime)) {
            is LetterUploadResult.Done -> AttachmentUploadResult.Uploaded(
                UploadedFile(name, result.key, LetterAttachment.typeFromMimeType(mime)),
            )
            is LetterUploadResult.Failed -> AttachmentUploadResult.Refused(result.message)
        }
}
