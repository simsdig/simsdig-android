package com.android.feature.letter.ui.request.form

import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.model.request.RevisionItem
import java.time.LocalDate

/** The answers as the server wants them; a blank optional field is left out. Call only on a validated form. */
fun RequestFormState.toFieldValues(): Map<String, RequestFieldValue> {
    val fields = type?.fields.orEmpty()
    val values = linkedMapOf<String, RequestFieldValue>()
    for (field in fields) {
        val value = when (field.kind) {
            FieldKind.DATE_RANGE -> {
                val start = answer(rangeStartKey(field.key)).trim().toLocalDateOrNull()
                val end = answer(rangeEndKey(field.key)).trim().toLocalDateOrNull()
                if (start != null && end != null) RequestFieldValue.DateRange(start, end) else null
            }
            FieldKind.DATE -> answer(field.key).trim().toLocalDateOrNull()?.let(RequestFieldValue::Date)
            FieldKind.NUMBER -> answer(field.key).trim().toLongOrNull()?.let(RequestFieldValue::Number)
            FieldKind.TIME -> answer(field.key).trim().takeIf { it.isNotEmpty() }?.let(RequestFieldValue::Time)
            else -> answer(field.key).trim().takeIf { it.isNotEmpty() }?.let(RequestFieldValue::Text)
        }
        if (value != null) values[field.key] = value
    }
    return values
}

fun RequestFormState.toAttachments(): List<LetterAttachment> =
    attachments.map { LetterAttachment(type = it.type, key = it.key, requirement = it.requirement) }

/** `...T00:00:00.000Z`, the wall-clock convention the detail screen reads by; blank stays blank. */
fun isoDate(date: String): String = if (date.isBlank()) "" else "${date}T00:00:00.000Z"

fun RequestFormState.toHours(): Hours? =
    if (offersHours && useHours) Hours(startTime = startTime, endTime = endTime) else null

/** The subject sent: what was typed, else the type's name (the server's own default). */
fun RequestFormState.subjectOrDefault(): String = subject.trim().ifEmpty { type?.name.orEmpty() }

/** The raw text of stored answers, to prefill a form from a letter. */
fun answersFrom(type: RequestType, values: Map<String, RequestFieldValue>): Map<String, String> {
    val answers = linkedMapOf<String, String>()
    for (field in type.fields) {
        when (val value = values[field.key] ?: continue) {
            is RequestFieldValue.Text -> answers[field.key] = value.value
            is RequestFieldValue.Number -> answers[field.key] = value.value.toString()
            is RequestFieldValue.Date -> answers[field.key] = value.value.toString()
            is RequestFieldValue.Time -> answers[field.key] = value.value
            is RequestFieldValue.DateRange -> {
                answers[rangeStartKey(field.key)] = value.start.toString()
                answers[rangeEndKey(field.key)] = value.end.toString()
            }
        }
    }
    return answers
}

/**
 * TU's per-item notes, placed on the field or requirement whose label is the item (case-insensitive,
 * trimmed). Items that name nothing on the form stay in the banner only.
 */
fun inlineRevisionNotes(type: RequestType?, items: List<RevisionItem>): Map<String, String> {
    val notes = linkedMapOf<String, String>()
    for (item in items) {
        val name = item.item.trim()
        val key = when {
            name.equals("Keperluan", ignoreCase = true) -> FormKeys.REASON
            name.equals("Judul", ignoreCase = true) -> FormKeys.SUBJECT
            else -> type?.fields?.firstOrNull { it.label.trim().equals(name, ignoreCase = true) }?.key
                ?: type?.uploadRequirements?.firstOrNull { it.label.trim().equals(name, ignoreCase = true) }
                    ?.let { FormKeys.upload(it.key) }
        } ?: continue
        notes[key] = item.note
    }
    return notes
}

private fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()
