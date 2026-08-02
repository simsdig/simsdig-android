package com.android.core.common.user.editor

import android.util.Patterns

/**
 * The validators the profile field builder attaches to fields. Lifted verbatim from
 * `EditProfileViewModel` so the self-service and admin editors reject the same input for the same
 * reasons.
 */
object ProfileFieldValidators {

    fun email(required: Boolean): (String) -> String? = { value ->
        when {
            value.isBlank() -> if (required) "Email tidak boleh kosong" else null
            !Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
            else -> null
        }
    }

    /** Checks the length and the birth date encoded in digits 7-10, the way Dukcapil issues them. */
    fun nik(value: String): String? {
        if (value.isBlank()) return null
        if (!value.all { it.isDigit() }) return "NIK hanya boleh berisi angka"
        if (value.length != 16) return "NIK harus 16 digit"
        val day = value.substring(6, 8).toInt().let { if (it > 40) it - 40 else it }
        val month = value.substring(8, 10).toInt()
        if (day !in 1..31) return "Tanggal lahir pada NIK tidak valid"
        if (month !in 1..12) return "Bulan lahir pada NIK tidak valid"
        return null
    }

    fun phone(value: String): String? = when {
        value.isBlank() -> null
        value.length < 10 -> "Minimal 10 digit"
        value.length > 15 -> "Maksimal 15 digit"
        else -> null
    }

    /**
     * The tendik variant of [phone]: the same 10–15 range, but a too-long number reports the
     * "Minimal 10 digit" copy. Kept as its own function so the lift stays behaviour-preserving.
     */
    fun staffPhone(value: String): String? =
        if (value.isBlank() || value.length in 10..15) null else "Minimal 10 digit"

    /** Landline and parent phones accept a shorter number than a mobile one. */
    fun landline(value: String): String? = when {
        value.isBlank() -> null
        value.length < 7 -> "Minimal 7 digit"
        value.length > 15 -> "Maksimal 15 digit"
        else -> null
    }

    fun parentPhone(value: String): String? =
        if (value.isBlank() || value.length in 7..15) null else "7–15 digit"

    fun nonNegativeNumber(invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            value.toIntOrNull() == null -> "Harus berupa angka"
            value.toInt() < 0 -> invalidMessage
            else -> null
        }
    }

    /** Numeric field bounded on both ends, e.g. tinggi badan 50–250 cm. */
    fun boundedNumber(min: Int, max: Int, invalidMessage: String): (String) -> String? = { value ->
        val parsed = value.toIntOrNull()
        when {
            value.isBlank() -> null
            parsed == null -> "Harus berupa angka"
            parsed < min || parsed > max -> invalidMessage
            else -> null
        }
    }

    /** Digits with an upper bound on length, e.g. RT/RW (1–3 digits) or NISN/NIPD (max 10). */
    fun digitsWithMaxLength(max: Int, invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            !value.all(Char::isDigit) -> "Hanya boleh berisi angka"
            value.length > max -> invalidMessage
            else -> null
        }
    }

    /** Digits with a fixed length, e.g. NIP (18) — the school-managed numbers the admin form owns. */
    fun digitsWithExactLength(length: Int, invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            !value.all(Char::isDigit) -> "Hanya boleh berisi angka"
            value.length != length -> invalidMessage
            else -> null
        }
    }

    /** Digits-only field with a caller-supplied message, e.g. RT/RW/kode pos. */
    fun digitsOnly(invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            value.all(Char::isDigit) -> null
            else -> invalidMessage
        }
    }

    fun familyCardNumber(value: String): String? = when {
        value.isBlank() -> null
        !value.all { it.isDigit() } -> "Nomor KK hanya boleh berisi angka"
        value.length != 16 -> "Nomor KK harus 16 digit"
        else -> null
    }

    fun npwp(value: String): String? {
        val digitsOnly = value.filter { it.isDigit() }
        return when {
            value.isBlank() -> null
            digitsOnly.length !in 15..16 -> "NPWP harus 15 atau 16 digit"
            else -> null
        }
    }

    fun nuptk(value: String): String? = when {
        value.isBlank() -> null
        value.length != 16 -> "NUPTK harus 16 digit"
        else -> null
    }
}
