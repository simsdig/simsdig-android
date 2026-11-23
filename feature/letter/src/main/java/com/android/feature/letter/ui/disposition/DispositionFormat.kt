package com.android.feature.letter.ui.disposition

import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Person
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object DispositionFormat {

    private val indonesia = Locale("id", "ID")
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", indonesia)
    private val stampFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", indonesia)

    // Lists and detail carry plain dates, and a date-time keeps its first ten characters, so a
    // deadline never slides a day with the phone's zone.
    fun day(iso: String?): String {
        val date = parseDay(iso) ?: return "-"
        return dayFormat.format(date)
    }

    fun deadline(iso: String?): String? = parseDay(iso)?.let { "Batas ${dayFormat.format(it)}" }

    fun parseDay(iso: String?): LocalDate? =
        iso?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }

    fun stamp(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "-"
        return runCatching { stampFormat.format(Instant.parse(iso).atZone(zone)) }.getOrDefault(day(iso))
    }

    private val timeFormat = DateTimeFormatter.ofPattern("HH.mm", indonesia)
    private val shortDayFormat = DateTimeFormatter.ofPattern("d MMM", indonesia)

    /** "Hari ini 14.09", "Kemarin", "23 Nov", or the full day when the year differs. */
    fun relative(iso: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "-"
        val moment = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return day(iso)
        val today = now.atZone(zone).toLocalDate()
        val date = moment.toLocalDate()
        return when {
            date == today -> "Hari ini ${timeFormat.format(moment)}"
            date == today.minusDays(1) -> "Kemarin"
            date.year == today.year -> shortDayFormat.format(date)
            else -> dayFormat.format(date)
        }
    }

    private fun nameOf(person: Person?): String = person?.name ?: "Akun dihapus"

    private fun recipientText(event: DispositionEvent): String {
        val name = nameOf(event.recipient)
        return event.recipientPositionName?.let { "$name ($it)" } ?: name
    }

    private fun instructionText(instruction: Instruction?): String =
        instruction?.takeIf { it != Instruction.UNKNOWN }?.let { ": ${it.label}" }.orEmpty()

    /** The wording of the web's `describeDispositionEvent`, so both clients read the same history. */
    fun describeEvent(event: DispositionEvent, onInstruction: Boolean): String {
        val actor = nameOf(event.actor)
        val result = event.result?.label ?: "-"
        return when (event.kind) {
            EventKind.DISPOSED ->
                if (onInstruction) {
                    "$actor mencatat disposisi atas arahan kepala sekolah ke ${recipientText(event)}${instructionText(event.instruction)}"
                } else {
                    "$actor mendisposisi ke ${recipientText(event)}${instructionText(event.instruction)}"
                }
            EventKind.FORWARDED -> "$actor meneruskan ke ${recipientText(event)}${instructionText(event.instruction)}"
            EventKind.RECIPIENT_REPLACED ->
                "$actor mengganti penerima ${nameOf(event.previousHolder)} dengan ${recipientText(event)}"
            EventKind.DEADLINE_CHANGED ->
                "$actor mengubah batas waktu menjadi ${event.deadline?.let { day(it) } ?: "-"}"
            EventKind.POINTS_SENT -> "$actor mengirim poin jawaban ke TU ($result)"
            EventKind.COMMENTED -> "$actor menulis komentar"
            EventKind.REPLY_ISSUED -> "Surat balasan terbit, menunggu hasil pertemuan"
            EventKind.CLOSED -> "$actor menutup disposisi ($result)"
            EventKind.VALIDATED -> "$actor memvalidasi identitas pemohon"
            EventKind.DATA_PREPARED -> "$actor mengunggah file data"
            EventKind.DATA_DECLINED -> "$actor menolak pengiriman data pribadi"
            // A kind a newer server adds still gets a line, without guessing its meaning.
            EventKind.UNKNOWN -> "$actor memperbarui disposisi"
        }
    }
}
