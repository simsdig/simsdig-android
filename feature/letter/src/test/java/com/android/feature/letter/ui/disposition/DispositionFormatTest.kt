package com.android.feature.letter.ui.disposition

import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class DispositionFormatTest {

    private fun event(
        kind: EventKind,
        actor: Person? = Person("u-1", "Kepala Sekolah"),
        recipient: Person? = null,
        previous: Person? = null,
        position: String? = null,
        instruction: Instruction? = null,
        deadline: String? = null,
        result: DispositionResult? = null,
    ) = DispositionEvent("e", kind, actor, recipient, previous, position, instruction, null, deadline, result, "2026-11-23T01:00:00.000Z")

    @Test
    fun `a relative date reads as today, yesterday, a short day or a full day`() {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = java.time.Instant.parse("2026-11-23T08:00:00Z")
        assertEquals("Hari ini 14.09", DispositionFormat.relative("2026-11-23T07:09:00Z", now, zone))
        assertEquals("Kemarin", DispositionFormat.relative("2026-11-22T03:00:00Z", now, zone))
        assertEquals("10 Nov", DispositionFormat.relative("2026-11-10T03:00:00Z", now, zone))
        assertEquals("10 Nov 2025", DispositionFormat.relative("2025-11-10T03:00:00Z", now, zone))
        assertEquals("-", DispositionFormat.relative(null, now, zone))
    }

    @Test
    fun `a day reads in Indonesian and a date-time keeps its date`() {
        assertEquals("25 Nov 2026", DispositionFormat.day("2026-11-25"))
        assertEquals("25 Nov 2026", DispositionFormat.day("2026-11-25T23:30:00.000Z"))
        assertEquals("-", DispositionFormat.day(null))
        assertEquals("-", DispositionFormat.day("kemarin"))
        assertEquals("Batas 25 Nov 2026", DispositionFormat.deadline("2026-11-25"))
        assertNull(DispositionFormat.deadline(null))
    }

    @Test
    fun `a timestamp is shown in the given zone`() {
        assertEquals("23 Nov 2026, 09.00", DispositionFormat.stamp("2026-11-23T01:00:00.000Z", ZoneId.of("Asia/Makassar")))
    }

    @Test
    fun `dispose and forward name the recipient with the position and the instruction`() {
        val ratna = Person("u-9", "Bu Ratna")
        assertEquals(
            "Kepala Sekolah mendisposisi ke Bu Ratna (Waka Kurikulum): Tindak lanjuti",
            DispositionFormat.describeEvent(
                event(EventKind.DISPOSED, recipient = ratna, position = "Waka Kurikulum", instruction = Instruction.FOLLOW_UP),
                onInstruction = false,
            ),
        )
        assertEquals(
            "Kepala Sekolah mencatat disposisi atas arahan kepala sekolah ke Bu Ratna: Arsipkan",
            DispositionFormat.describeEvent(event(EventKind.DISPOSED, recipient = ratna, instruction = Instruction.ARCHIVE), onInstruction = true),
        )
        assertEquals(
            "Kepala Sekolah meneruskan ke Bu Ratna",
            DispositionFormat.describeEvent(event(EventKind.FORWARDED, recipient = ratna), onInstruction = false),
        )
    }

    @Test
    fun `the other kinds follow the web wording and a deleted account reads Akun dihapus`() {
        assertEquals(
            "Kepala Sekolah mengganti penerima Akun dihapus dengan Akun dihapus",
            DispositionFormat.describeEvent(event(EventKind.RECIPIENT_REPLACED), onInstruction = false),
        )
        assertEquals(
            "Kepala Sekolah mengubah batas waktu menjadi 30 Nov 2026",
            DispositionFormat.describeEvent(event(EventKind.DEADLINE_CHANGED, deadline = "2026-11-30"), onInstruction = false),
        )
        assertEquals(
            "Kepala Sekolah mengirim poin jawaban ke TU (Dibalas)",
            DispositionFormat.describeEvent(event(EventKind.POINTS_SENT, result = DispositionResult.REPLIED), onInstruction = false),
        )
        assertEquals("Kepala Sekolah menulis komentar", DispositionFormat.describeEvent(event(EventKind.COMMENTED), false))
        assertEquals(
            "Surat balasan terbit, menunggu hasil pertemuan",
            DispositionFormat.describeEvent(event(EventKind.REPLY_ISSUED, actor = null), false),
        )
        assertEquals(
            "Akun dihapus menutup disposisi (Diarsip)",
            DispositionFormat.describeEvent(event(EventKind.CLOSED, actor = null, result = DispositionResult.ARCHIVED), false),
        )
        assertEquals("Kepala Sekolah memvalidasi identitas pemohon", DispositionFormat.describeEvent(event(EventKind.VALIDATED), false))
        assertEquals("Kepala Sekolah mengunggah file data", DispositionFormat.describeEvent(event(EventKind.DATA_PREPARED), false))
        assertEquals("Kepala Sekolah menolak pengiriman data pribadi", DispositionFormat.describeEvent(event(EventKind.DATA_DECLINED), false))
        assertEquals("Kepala Sekolah memperbarui disposisi", DispositionFormat.describeEvent(event(EventKind.UNKNOWN), false))
    }
}
