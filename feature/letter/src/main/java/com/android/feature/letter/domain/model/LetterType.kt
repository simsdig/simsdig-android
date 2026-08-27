package com.android.feature.letter.domain.model

enum class LetterType(
    val apiKey: String,
    val label: String,
    /**
     * Whether the letter needs a name besides the applicant's own.
     *
     * The applicant is now one of the names the letter carries (CR-741), so `recipientIds` only has
     * to hold one id and the applicant satisfies that alone. Who still needs a *second* person is a
     * separate rule: Surat Tugas may name only the applicant — a teacher assigning a duty to
     * themselves (CR-742) — and so may a Kustom. Every other type is refused with `E-350016`.
     */
    val requiresSecondName: Boolean
) {
    DUTY_ASSIGNMENT("DUTY_ASSIGNMENT", "Surat Tugas", requiresSecondName = false),
    EXIT_PERMIT("EXIT_PERMIT", "Surat Izin Keluar", requiresSecondName = true),
    DISPENSATION("DISPENSATION", "Surat Dispensasi", requiresSecondName = true),
    ACTIVE_STUDENT("ACTIVE_STUDENT", "Surat Keterangan Aktif", requiresSecondName = true),
    RECOMMENDATION("RECOMMENDATION", "Surat Rekomendasi", requiresSecondName = true),
    CUSTOM("CUSTOM", "Kustomisasi Surat", requiresSecondName = false);

    companion object {
        fun fromApiKey(key: String?): LetterType =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: CUSTOM
    }
}
