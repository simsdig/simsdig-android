package com.android.feature.letter.domain.model.disposition

import com.android.feature.letter.domain.model.ChipTone
import com.android.feature.letter.domain.model.StatusChip
import com.android.feature.letter.domain.model.disposition.DeadlineState.MET
import com.android.feature.letter.domain.model.disposition.DeadlineState.ON_TRACK
import com.android.feature.letter.domain.model.disposition.DeadlineState.OVERDUE
import org.junit.Assert.assertEquals
import org.junit.Test

class DispositionChipsTest {

    private fun chip(
        status: DispositionStatus,
        result: DispositionResult? = null,
        deadline: DeadlineState = ON_TRACK,
        reply: OutgoingLetterStatus? = null,
        forwarded: Boolean = false,
    ) = dispositionChip(status, result, deadline, reply, forwarded)

    @Test
    fun `open reads Didisposisi and an overdue one reads Lewat batas waktu`() {
        assertEquals(StatusChip("Didisposisi", ChipTone.INFO), chip(DispositionStatus.OPEN))
        assertEquals(
            StatusChip("Lewat batas waktu", ChipTone.ERROR),
            chip(DispositionStatus.OPEN, deadline = OVERDUE),
        )
    }

    @Test
    fun `open and forwarded reads Diteruskan, unless it is overdue`() {
        assertEquals("Diteruskan", chip(DispositionStatus.OPEN, forwarded = true).label)
        assertEquals("Lewat batas waktu", chip(DispositionStatus.OPEN, deadline = OVERDUE, forwarded = true).label)
    }

    @Test
    fun `awaiting reply with no letter or one still being drafted reads Menunggu surat balasan`() {
        listOf(
            null,
            OutgoingLetterStatus.DRAFT,
            OutgoingLetterStatus.RETURNED_BY_COORDINATOR,
            OutgoingLetterStatus.RETURNED_BY_PRINCIPAL,
        ).forEach {
            assertEquals(
                StatusChip("Menunggu surat balasan", ChipTone.WARNING),
                chip(DispositionStatus.AWAITING_REPLY, reply = it),
            )
        }
    }

    @Test
    fun `awaiting reply follows the reply letter through review, approval and signature`() {
        fun label(s: OutgoingLetterStatus) = chip(DispositionStatus.AWAITING_REPLY, reply = s).label
        assertEquals("Menunggu pemeriksaan", label(OutgoingLetterStatus.AWAITING_REVIEW))
        assertEquals("Menunggu persetujuan", label(OutgoingLetterStatus.AWAITING_APPROVAL))
        assertEquals("Menunggu tanda tangan", label(OutgoingLetterStatus.APPROVED))
        assertEquals("Menunggu tanda tangan", label(OutgoingLetterStatus.AWAITING_SIGNATURE))
    }

    @Test
    fun `the other awaiting statuses keep their own label`() {
        assertEquals("Menunggu pertemuan", chip(DispositionStatus.AWAITING_MEETING).label)
        assertEquals("Menunggu validasi", chip(DispositionStatus.AWAITING_VALIDATION).label)
        assertEquals("Menunggu data", chip(DispositionStatus.AWAITING_DATA).label)
        assertEquals(ChipTone.WARNING, chip(DispositionStatus.AWAITING_DATA).tone)
    }

    @Test
    fun `closed carries the result when there is one`() {
        assertEquals(
            StatusChip("Tertutup · Dibalas", ChipTone.SUCCESS),
            chip(DispositionStatus.CLOSED, DispositionResult.REPLIED, MET),
        )
        assertEquals(StatusChip("Tertutup", ChipTone.SUCCESS), chip(DispositionStatus.CLOSED))
    }

    @Test
    fun `an unknown status is neutral`() {
        assertEquals(ChipTone.NEUTRAL, chip(DispositionStatus.UNKNOWN).tone)
    }

    @Test
    fun `the list item overload cannot know about forwarding or the reply letter`() {
        val item = DispositionListItem(
            id = "d", status = DispositionStatus.AWAITING_REPLY, result = DispositionResult.REPLIED, decision = null,
            instruction = Instruction.PREPARE_REPLY, deadline = null, deadlineState = ON_TRACK, holder = null,
            draftByHolder = false, pointsSentAt = null, closedAt = null, createdAt = "", updatedAt = "",
            letter = IncomingLetter("l", null, "", "", null, "", "", Nature.ORDINARY, "", ""),
        )
        assertEquals("Menunggu surat balasan", dispositionChip(item).label)
    }

    @Test
    fun `the detail overload reads the reply letter and the events`() {
        val item = DispositionListItem(
            id = "d", status = DispositionStatus.AWAITING_REPLY, result = null, decision = null,
            instruction = Instruction.PREPARE_REPLY, deadline = null, deadlineState = ON_TRACK, holder = null,
            draftByHolder = false, pointsSentAt = null, closedAt = null, createdAt = "", updatedAt = "",
            letter = IncomingLetter("l", null, "", "", null, "", "", Nature.ORDINARY, "", ""),
        )
        val detail = Disposition(
            item, null, null, null, null, emptyList(), null, emptyList(), null, emptyList(), emptyList(),
            ReplyLetter("r", OutgoingLetterStatus.AWAITING_APPROVAL),
        )
        assertEquals("Menunggu persetujuan", dispositionChip(detail).label)
    }
}
