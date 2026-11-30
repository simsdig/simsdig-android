package com.android.feature.letter.ui.request.form

import com.android.core.common.FieldError
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.RequestField
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The rules the server checks, run on the phone first so the user sees every problem at once. */
object RequestFormValidator {

    const val TEXT_MAX = 255
    const val TEXTAREA_MAX = 2000
    const val REASON_MAX = 1000
    const val SUBJECT_MIN = 3
    const val SUBJECT_MAX = 255
    const val MAX_RANGE_DAYS = 90L

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val PHONE = Regex("^\\+?[0-9]{8,15}$")

    /** Error message by key (see [FormKeys] and the field keys); empty means the form may be sent. */
    fun validate(state: RequestFormState): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val type = state.type

        val subject = state.subject.trim()
        when {
            subject.isEmpty() && type == null -> errors[FormKeys.SUBJECT] = "Judul wajib diisi"
            subject.isNotEmpty() && subject.length < SUBJECT_MIN -> errors[FormKeys.SUBJECT] = "Judul minimal $SUBJECT_MIN karakter"
            subject.length > SUBJECT_MAX -> errors[FormKeys.SUBJECT] = "Judul maksimal $SUBJECT_MAX karakter"
        }

        val reason = state.reason.trim()
        when {
            reason.isEmpty() -> errors[FormKeys.REASON] = "Keperluan wajib diisi"
            reason.length > REASON_MAX -> errors[FormKeys.REASON] = "Keperluan maksimal $REASON_MAX karakter"
        }

        type?.fields?.forEach { field -> validateField(field, state)?.let { errors[field.key] = it } }

        validateDates(state)?.let { (key, message) -> errors[key] = message }
        if (state.useHours && state.offersHours) validateHours(state)?.let { errors[FormKeys.HOURS] = it }

        type?.uploadRequirements?.forEach { requirement ->
            if (requirement.required && state.attachmentsFor(requirement.key).isEmpty()) {
                errors[FormKeys.upload(requirement.key)] = "${requirement.label} wajib diunggah"
            }
        }
        // A type of the REVIEW flow carries its evidence: at least one file, whatever the type asks for (E-630009).
        if (type?.fulfillment == Fulfillment.REVIEW && state.attachments.isEmpty() && FormKeys.ATTACHMENTS !in errors) {
            errors[FormKeys.ATTACHMENTS] = "Lampiran wajib diunggah"
        }
        if (state.attachments.size > RequestFormState.MAX_ATTACHMENTS) {
            errors[FormKeys.ATTACHMENTS] = "Maksimal ${RequestFormState.MAX_ATTACHMENTS} lampiran"
        }
        return errors
    }

    private fun validateField(field: RequestField, state: RequestFormState): String? {
        if (field.kind == FieldKind.DATE_RANGE) return validateRange(field, state)
        val value = state.answer(field.key).trim()
        if (value.isEmpty()) return if (field.required) "${field.label} wajib diisi" else null
        return when (field.kind) {
            FieldKind.TEXT -> lengthError(field, value, field.maxLength ?: TEXT_MAX)
            FieldKind.TEXTAREA -> lengthError(field, value, field.maxLength ?: TEXTAREA_MAX)
            FieldKind.NUMBER -> numberError(field, value)
            FieldKind.EMAIL -> if (EMAIL.matches(value)) null else "Format email tidak valid"
            FieldKind.PHONE -> if (PHONE.matches(value.replace(" ", "").replace("-", ""))) null else "Nomor telepon tidak valid"
            FieldKind.SELECT -> if (value in field.options) null else "Pilihan tidak valid"
            FieldKind.DATE -> if (parseDate(value) != null) null else "Tanggal tidak valid"
            FieldKind.TIME -> if (parseTime(value) != null) null else "Waktu tidak valid"
            FieldKind.DATE_RANGE -> null
        }
    }

    private fun lengthError(field: RequestField, value: String, max: Int): String? =
        if (value.length > max) "${field.label} maksimal $max karakter" else null

    private fun numberError(field: RequestField, value: String): String? {
        val number = value.toLongOrNull() ?: return "${field.label} harus berupa bilangan bulat"
        val min = field.min
        val max = field.max
        return when {
            min != null && number < min -> "${field.label} minimal $min"
            max != null && number > max -> "${field.label} maksimal $max"
            else -> null
        }
    }

    private fun validateRange(field: RequestField, state: RequestFormState): String? {
        val startText = state.answer(rangeStartKey(field.key)).trim()
        val endText = state.answer(rangeEndKey(field.key)).trim()
        if (startText.isEmpty() && endText.isEmpty()) return if (field.required) "${field.label} wajib diisi" else null
        if (startText.isEmpty() || endText.isEmpty()) return "Tanggal mulai dan selesai wajib diisi"
        val start = parseDate(startText)
        val end = parseDate(endText)
        return when {
            start == null || end == null -> "Tanggal tidak valid"
            end.isBefore(start) -> "Tanggal selesai tidak boleh kurang dari tanggal mulai"
            else -> null
        }
    }

    private fun validateDates(state: RequestFormState): Pair<String, String>? {
        val beginText = state.beginDate.trim()
        val endText = state.endDate.trim()
        if (state.datesRequired) {
            if (beginText.isEmpty()) return FormKeys.BEGIN_DATE to "Tanggal mulai wajib diisi"
            if (endText.isEmpty()) return FormKeys.END_DATE to "Tanggal selesai wajib diisi"
        }
        if (beginText.isEmpty() || endText.isEmpty()) return null
        val begin = parseDate(beginText) ?: return FormKeys.BEGIN_DATE to "Tanggal mulai tidak valid"
        val end = parseDate(endText) ?: return FormKeys.END_DATE to "Tanggal selesai tidak valid"
        return when {
            end.isBefore(begin) -> FormKeys.END_DATE to "Tanggal selesai tidak boleh kurang dari tanggal mulai"
            ChronoUnit.DAYS.between(begin, end) > MAX_RANGE_DAYS -> FormKeys.END_DATE to "Rentang tanggal maksimal $MAX_RANGE_DAYS hari"
            else -> null
        }
    }

    private fun validateHours(state: RequestFormState): String? {
        if (state.startTime.isBlank() || state.endTime.isBlank()) return "Jam mulai dan jam selesai wajib diisi"
        val start = parseTime(state.startTime) ?: return "Jam mulai tidak valid"
        val end = parseTime(state.endTime) ?: return "Jam selesai tidak valid"
        return if (end.isAfter(start)) null else "Jam selesai harus setelah jam mulai"
    }

    private fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    private fun parseTime(text: String): LocalTime? = runCatching { LocalTime.parse(text) }.getOrNull()

    /**
     * Server errors keyed like the form: `fieldValues.<key>` and `fields.<key>` land on the field,
     * `attachments.<requirement>` on its requirement; the rest keep their request key.
     */
    fun serverErrors(fieldErrors: List<FieldError>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        fieldErrors.forEach { error ->
            val field = error.field
            val key = when {
                field.startsWith("fieldValues.") -> field.removePrefix("fieldValues.").substringBefore('.')
                field.startsWith("fields.") -> field.removePrefix("fields.").substringBefore('.')
                field.startsWith("attachments.") -> {
                    val rest = field.removePrefix("attachments.")
                    // `attachments.0.key` is a position, `attachments.<requirement>` names the row.
                    if (rest.firstOrNull()?.isDigit() == false) FormKeys.upload(rest.substringBefore('.')) else FormKeys.ATTACHMENTS
                }
                else -> field
            }
            result.putIfAbsent(key, error.message)
        }
        return result
    }
}
