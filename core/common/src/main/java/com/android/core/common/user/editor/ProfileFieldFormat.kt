package com.android.core.common.user.editor

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Value formatting shared by the profile editors. Lifted verbatim from `:feature:profile`'s
 * `ProfileUtils` so the field renderer (`:core:designsystem`) and the field builder agree on how an
 * ISO date or an E.164 phone number is shown and stored.
 */

/** `2008-05-17T00:00:00.000Z` (or `2008-05-17`) → `17 Mei 2008`. Returns the input on failure. */
fun parseIsoToDisplay(isoDate: String): String {
    if (isoDate.isBlank()) return ""
    return try {
        val utc = TimeZone.getTimeZone("UTC")

        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
        isoFormat.timeZone = utc

        val simpleFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        simpleFormat.timeZone = utc

        val outputFormat = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
        outputFormat.timeZone = utc

        val date = try {
            isoFormat.parse(isoDate)
        } catch (e: Exception) {
            simpleFormat.parse(isoDate)
        }

        date?.let { outputFormat.format(it) } ?: isoDate
    } catch (e: Exception) {
        isoDate
    }
}

/** `17 Mei 2008` → `2008-05-17T00:00:00.000Z`. Returns the input on failure. */
fun parseDisplayToIso(displayDate: String): String {
    if (displayDate.isBlank()) return ""
    return try {
        val utc = TimeZone.getTimeZone("UTC")

        val inputFormat = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
        inputFormat.timeZone = utc

        val outputFormat = SimpleDateFormat("yyyy-MM-dd'T'00:00:00.000'Z'", Locale.getDefault())
        outputFormat.timeZone = utc

        val date = inputFormat.parse(displayDate)
        date?.let { outputFormat.format(it) } ?: displayDate
    } catch (e: Exception) {
        displayDate
    }
}

/** `628123…` → `08123…`; anything else is returned unchanged. */
fun formatPhoneForDisplay(phone: String): String {
    if (phone.isBlank()) return ""
    val cleanPhone = phone.removePrefix("+")
    return if (cleanPhone.startsWith("62")) {
        "0" + cleanPhone.substring(2)
    } else {
        phone
    }
}
