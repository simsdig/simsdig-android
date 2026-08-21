package com.android.feature.studentcard.domain.model

/**
 * The rendered card as it came off the wire: one two-sided PDF at 85.6 x 54 mm, page 1 the front
 * and page 2 the back.
 *
 * The bytes are held once and used for both jobs — rendering the two sides on screen and writing
 * the file to Downloads — so opening the screen and then downloading costs one request, not two.
 * Core generates it per request and stores nothing, so there is no id or URL to keep.
 */
data class StudentCardDocument(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String = PDF_MIME_TYPE,
) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StudentCardDocument) return false
        return fileName == other.fileName && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        return result
    }

    companion object {
        const val PDF_MIME_TYPE = "application/pdf"
    }
}
