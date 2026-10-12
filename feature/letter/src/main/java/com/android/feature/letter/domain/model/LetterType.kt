package com.android.feature.letter.domain.model

enum class LetterType(
    val apiKey: String,
    val label: String
) {
    DUTY_ASSIGNMENT("DUTY_ASSIGNMENT", "Surat Tugas"),

    /** Discontinued (CR-907): never offered on create, kept so existing letters still map. */
    EXIT_PERMIT("EXIT_PERMIT", "Surat Izin Keluar"),
    DISPENSATION("DISPENSATION", "Surat Dispensasi"),
    ACTIVE_STUDENT("ACTIVE_STUDENT", "Surat Keterangan Aktif"),
    RECOMMENDATION("RECOMMENDATION", "Surat Rekomendasi"),
    CUSTOM("CUSTOM", "Kustomisasi Surat");

    companion object {
        fun fromApiKey(key: String?): LetterType =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: CUSTOM
    }
}
