package com.android.feature.letter.ui

import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.ui.components.DocumentRow
import com.android.feature.letter.ui.components.DocumentSource
import com.android.feature.letter.ui.detail.formatDate
import com.android.feature.letter.ui.components.LetterItemData
import com.android.feature.letter.util.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object LetterUiMapper {

    private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("id-ID"))

    /** [zone] is the school's: a document is dated by the school's day. */
    fun toUiModel(letter: Letter, zone: ZoneId): LetterItemData {
        val createdAtMillis = DateUtils.parseIsoToMillis(letter.createdAt)
        return LetterItemData(
            id = letter.id ?: "",
            title = letter.subject ?: "Tanpa Judul",
            description = letter.reason ?: "-",
            createdAt = createdAtMillis,
            formattedDate = DateUtils.formatDate(createdAtMillis),
            stage = letter.stage,
            typeLabel = letter.typeName ?: LetterType.fromApiKey(letter.letterType).label,
            reviewerName = letter.reviewer,
            appointmentLabel = letter.appointment?.let(::appointmentSummary),
            document = toDocument(letter, zone),
        )
    }

    /**
     * A finished request that ends in a letter is a document. The list never carries the signed PDF, number
     * or validity (the detail does), so the row stands on the stage and the fulfillment alone, is dated by the
     * last update and opens the request detail, whose Surat card has Lihat and Unduh. An appointment, a
     * service or an approval produces no letter and is no document.
     */
    fun toDocument(letter: Letter, zone: ZoneId): DocumentRow? {
        val id = letter.id?.takeIf { it.isNotBlank() } ?: return null
        if (letter.stage != RequestStage.DONE && letter.stage != RequestStage.ACCEPTED) return null
        if (letter.fulfillment != null &&
            letter.fulfillment != Fulfillment.LETTER && letter.fulfillment != Fulfillment.REVIEW
        ) return null
        val updatedAt = letter.updatedAt
        return DocumentRow(
            key = "request:$id",
            id = id,
            title = letter.subject ?: "Tanpa Judul",
            typeName = letter.typeName ?: LetterType.fromApiKey(letter.letterType).label,
            detail = updatedAt?.takeIf { it.isNotBlank() }?.let { formatDate(it, zone) }.orEmpty(),
            source = DocumentSource.REQUEST,
            validity = null,
            sortAt = sortMillis(updatedAt),
        )
    }

    fun toDocument(document: SharedDocument, zone: ZoneId): DocumentRow = DocumentRow(
        key = "shared:${document.id}",
        id = document.id,
        title = document.subject.ifBlank { "Tanpa Judul" },
        typeName = document.typeName,
        detail = documentDetail(document.number, document.letterDate, zone),
        source = DocumentSource.SHARED,
        validity = document.validity,
        sortAt = sortMillis(document.completedAt ?: document.letterDate),
    )

    private fun documentDetail(number: String?, date: String?, zone: ZoneId): String =
        listOfNotNull(number?.takeIf { it.isNotBlank() }, date?.takeIf { it.isNotBlank() }?.let { formatDate(it, zone) })
            .joinToString(" \u00b7 ")

    // An instant when the server sent one, midnight of the day when it sent a date, 0 otherwise.
    private fun sortMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDate.parse(raw.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
                .getOrDefault(0L)
    }

    /** "20 Nov, 08:00": the day without the year, since a list card shows what is coming up. */
    fun appointmentSummary(appointment: Appointment): String {
        val day = runCatching { LocalDate.parse(appointment.date).format(shortDay) }.getOrDefault(appointment.date)
        return "$day, ${appointment.startTime}"
    }
}
