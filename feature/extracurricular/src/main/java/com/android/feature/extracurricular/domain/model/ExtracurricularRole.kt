package com.android.feature.extracurricular.domain.model

enum class ExtracurricularRole(val apiKey: String, val label: String) {
    HEAD("HEAD", "Ketua"),
    COACH("COACH", "Pelatih"),
    MEMBER("MEMBER", "Anggota"),
    OTHER("OTHER", "Lainnya");

    companion object {
        fun fromApiKey(key: String?): ExtracurricularRole =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: MEMBER
    }
}
