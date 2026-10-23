package com.android.feature.studentcard.domain.model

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
