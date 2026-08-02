package com.android.core.common.user.editor

/**
 * The bounded-number validators whose limits differ between the two editors.
 *
 * Everything else in [ProfileFieldValidators] is a format check — a NIK is sixteen digits wherever
 * it is typed — but the numeric ranges are not: Edit Profil has always used tighter, human ranges
 * (tinggi 50–250 cm) while Core accepts a wider one (30–500). Using the self-service range in the
 * admin form would reject a value the server would have stored, so the range travels on the policy
 * instead of being hard-coded in [ProfileFieldBuilder].
 *
 * [SelfService] reproduces what Edit Profil validated before the engine was lifted, down to the
 * fields it left unvalidated; [Server] is Core's own schema.
 */
class ProfileFieldRules(
    val height: (String) -> String?,
    val weight: (String) -> String?,
    val headCircumference: (String) -> String?,
    val distance: (String) -> String?,
    val travelTime: (String) -> String?,
    val birthOrder: (String) -> String?,
    val siblingCount: (String) -> String?,
    val rtRw: (String) -> String?,
) {
    companion object {

        val SelfService = ProfileFieldRules(
            height = ProfileFieldValidators.boundedNumber(50, 250, "Tinggi tidak valid"),
            weight = ProfileFieldValidators.boundedNumber(10, 300, "Berat tidak valid"),
            headCircumference = ProfileFieldValidators.boundedNumber(30, 70, "Lingkar kepala tidak valid"),
            distance = ProfileFieldValidators.nonNegativeNumber("Jarak tidak valid"),
            travelTime = ProfileFieldValidators.nonNegativeNumber("Waktu tidak valid"),
            birthOrder = { null },
            siblingCount = { null },
            rtRw = ProfileFieldValidators.digitsOnly("Hanya boleh angka"),
        )

        /** Mirrors the ranges `CreateStudentSchema` enforces server-side. */
        val Server = ProfileFieldRules(
            height = ProfileFieldValidators.boundedNumber(30, 500, "Tinggi harus 30–500 cm"),
            weight = ProfileFieldValidators.boundedNumber(3, 500, "Berat harus 3–500 kg"),
            headCircumference = ProfileFieldValidators.boundedNumber(10, 70, "Lingkar kepala harus 10–70 cm"),
            distance = ProfileFieldValidators.boundedNumber(0, 100_000, "Jarak harus 0–100.000"),
            travelTime = ProfileFieldValidators.boundedNumber(0, 300, "Waktu tempuh harus 0–300 menit"),
            birthOrder = ProfileFieldValidators.boundedNumber(1, 20, "Anak ke- harus 1–20"),
            siblingCount = ProfileFieldValidators.boundedNumber(0, 99, "Jumlah saudara harus 0–99"),
            rtRw = ProfileFieldValidators.digitsWithMaxLength(3, "Maksimal 3 angka"),
        )
    }
}
