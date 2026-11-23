package com.android.feature.letter.ui.request.form

import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.ui.components.DropdownOption

/** A file already uploaded; [requirement] is the upload requirement it answers, null for an extra. */
data class FormAttachment(
    val fileName: String,
    val key: String,
    /** `PHOTO` or `DOCUMENT`. */
    val type: String,
    val requirement: String? = null,
)

/**
 * Everything the type-driven form holds, as typed. [answers] keeps the raw text of each field by key;
 * a DATE_RANGE keeps its two ends under [rangeStartKey] and [rangeEndKey].
 */
data class RequestFormState(
    /** Null on a letter of the older contract being revised: the form is then subject, reason and dates. */
    val type: RequestType? = null,
    /** On a letter without [type]: whether it carries a date range. */
    val legacyDated: Boolean = false,
    val subject: String = "",
    val reason: String = "",
    val answers: Map<String, String> = emptyMap(),
    val beginDate: String = "",
    val endDate: String = "",
    val useHours: Boolean = false,
    val startTime: String = "",
    val endTime: String = "",
    // Labels travel with the ids: the picker's options are only the latest search result (SG-457).
    val recipients: List<DropdownOption<String>> = emptyList(),
    val attachments: List<FormAttachment> = emptyList(),
    /** Uploads in flight by slot (a requirement key, or [EXTRAS_SLOT]), so the cap counts them too. */
    val pendingUploads: Map<String, Int> = emptyMap(),
    val isPrinted: Boolean = false,
) {
    /** A dated type, or an older letter that carried dates: the range is asked for and required. */
    val datesRequired: Boolean get() = type?.isDated ?: legacyDated

    /** Hours are offered for a dated type only. */
    val offersHours: Boolean get() = type?.isDated == true

    /**
     * Names belong to the kinds that had them: a letter of the older contract and a type with a legacy kind
     * name people; a type of its own names its applicant alone, whatever the body sends.
     */
    val namesPeople: Boolean get() = type == null || type.legacyType != null

    val extras: List<FormAttachment> get() = attachments.filter { it.requirement == null }

    val pendingCount: Int get() = pendingUploads.values.sum()

    val isUploading: Boolean get() = pendingCount > 0

    fun attachmentsFor(requirementKey: String): List<FormAttachment> =
        attachments.filter { it.requirement == requirementKey }

    fun pendingFor(slot: String?): Int = pendingUploads[slot ?: EXTRAS_SLOT] ?: 0

    /** Files still allowed in total, counting uploads in flight. */
    val remainingSlots: Int get() = (MAX_ATTACHMENTS - attachments.size - pendingCount).coerceAtLeast(0)

    fun answer(key: String): String = answers[key].orEmpty()

    fun withAnswer(key: String, value: String): RequestFormState = copy(answers = answers + (key to value))

    fun withPending(slot: String?, delta: Int): RequestFormState {
        val name = slot ?: EXTRAS_SLOT
        val next = ((pendingUploads[name] ?: 0) + delta).coerceAtLeast(0)
        return copy(pendingUploads = if (next == 0) pendingUploads - name else pendingUploads + (name to next))
    }

    companion object {
        const val MAX_ATTACHMENTS = 10
    }
}

/** The slot of files that answer no requirement. */
const val EXTRAS_SLOT = "__extras__"

fun rangeStartKey(fieldKey: String) = "$fieldKey.start"
fun rangeEndKey(fieldKey: String) = "$fieldKey.end"

/** Error keys that are not a field key. */
object FormKeys {
    const val SUBJECT = "subject"
    const val REASON = "reason"
    const val BEGIN_DATE = "beginDate"
    const val END_DATE = "endDate"
    const val HOURS = "hours"
    const val RECIPIENTS = "recipientIds"
    const val ATTACHMENTS = "attachments"

    /** The error (and the TU note) of one upload requirement. */
    fun upload(requirementKey: String) = "attachments.$requirementKey"
}
