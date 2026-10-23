package com.android.core.common.user.editor

import android.util.Patterns

object ProfileFieldValidators {

    fun email(required: Boolean): (String) -> String? = { value ->
        when {
            value.isBlank() -> if (required) "Email tidak boleh kosong" else null
            !Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
            else -> null
        }
    }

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

    fun staffPhone(value: String): String? =
        if (value.isBlank() || value.length in 10..15) null else "Minimal 10 digit"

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

    fun boundedNumber(min: Int, max: Int, invalidMessage: String): (String) -> String? = { value ->
        val parsed = value.toIntOrNull()
        when {
            value.isBlank() -> null
            parsed == null -> "Harus berupa angka"
            parsed < min || parsed > max -> invalidMessage
            else -> null
        }
    }

    fun digitsWithMaxLength(max: Int, invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            !value.all(Char::isDigit) -> "Hanya boleh berisi angka"
            value.length > max -> invalidMessage
            else -> null
        }
    }

    fun digitsWithExactLength(length: Int, invalidMessage: String): (String) -> String? = { value ->
        when {
            value.isBlank() -> null
            !value.all(Char::isDigit) -> "Hanya boleh berisi angka"
            value.length != length -> invalidMessage
            else -> null
        }
    }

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
