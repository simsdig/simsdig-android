package com.android.feature.letter.domain.model

data class Person(val id: String, val name: String)

data class LetterFile(val type: LetterFileType, val key: String)

enum class LetterFileType {
    PHOTO,
    DOCUMENT;

    companion object {
        // A file of an unknown kind is still a file, and the server only accepts these two.
        fun from(raw: String?): LetterFileType = entries.firstOrNull { it.name == raw } ?: DOCUMENT
    }
}
