package com.android.feature.letter.data.mapper

import com.android.feature.letter.DISPOSITION_LIST_JSON
import com.android.feature.letter.DISPOSITION_VIEW_JSON
import com.android.feature.letter.INCOMING_LETTER_JSON
import com.android.feature.letter.RECIPIENT_OPTIONS_JSON
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.disposition.IncomingLetterDto
import com.android.feature.letter.data.remote.dto.disposition.RecipientOptionsDto
import com.android.feature.letter.dispositionEnvelope
import com.android.feature.letter.dispositionGson
import com.android.feature.letter.dispositionListEnvelope
import com.android.feature.letter.domain.model.disposition.DeadlineState
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.DispositionStatus
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DispositionMapperTest {

    private val view = DispositionMapper.toView(dispositionEnvelope(DISPOSITION_VIEW_JSON).result!!)

    @Test
    fun `the detail maps scalars, people and the letter summary`() {
        val disposition = view.disposition!!
        assertEquals("disp-1", disposition.id)
        assertEquals(DispositionStatus.OPEN, disposition.status)
        assertEquals(Instruction.FOLLOW_UP, disposition.item.instruction)
        assertEquals(DeadlineState.ON_TRACK, disposition.deadlineState)
        assertEquals("2026-11-27", disposition.item.deadline)
        assertEquals("Bu Ratna", disposition.item.holder?.name)
        assertEquals("Kepala Sekolah", disposition.disposedBy?.name)
        assertNull(disposition.createdBy)
        assertNull(disposition.replyLetter)

        val letter = disposition.item.letter
        assertEquals("Undangan rapat koordinasi", letter.subject)
        assertEquals(Nature.URGENT, letter.nature)
        assertEquals("ltd-incoming-general", letter.letterTypeId)
        assertNull(letter.senderLetterNumber)
        assertFalse(letter.needsDecision)
    }

    @Test
    fun `events run oldest first and an unknown kind survives`() {
        val events = view.disposition!!.events
        assertEquals(listOf("ev-1", "ev-2", "ev-3"), events.map { it.id })
        assertEquals(EventKind.DISPOSED, events[0].kind)
        assertEquals("Waka Kurikulum", events[1].recipientPositionName)
        assertEquals(EventKind.UNKNOWN, events[2].kind)
        assertNull(events[2].actor)
        assertTrue(view.disposition!!.wasForwarded)
    }

    @Test
    fun `can flags and default deadlines are keyed by nature`() {
        assertTrue(view.can.forward)
        assertTrue(view.can.close)
        assertFalse(view.can.dispose)
        assertEquals("2026-11-25", view.defaultDeadlines?.get(Nature.URGENT))
        assertEquals("2026-11-24", view.defaultDeadlines?.get(Nature.VERY_URGENT))
    }

    @Test
    fun `a letter with no disposition and no can still maps`() {
        val mapped = DispositionMapper.toView(
            dispositionEnvelope("""{"success":true,"result":{"disposition":null,"can":null,"defaultDeadlines":null}}""").result!!
        )
        assertNull(mapped.disposition)
        assertFalse(mapped.can.forward)
        assertNull(mapped.defaultDeadlines)
    }

    @Test
    fun `a list page absorbs null rows and missing fields`() {
        val page = DispositionMapper.toPage(dispositionListEnvelope(DISPOSITION_LIST_JSON), 1, DispositionMapper::toListItem)

        assertEquals(2, page.items.size)
        assertEquals(5, page.total)
        assertTrue(page.hasMore)
        val first = page.items[0]
        assertEquals(DispositionResult.REPLIED, first.result)
        assertNull(first.holder)
        assertTrue(first.letter.isDataRequest)
        assertEquals(DispositionStatus.UNKNOWN, page.items[1].status)
        assertEquals(DeadlineState.UNKNOWN, page.items[1].deadlineState)
    }

    @Test
    fun `the last page has no more`() {
        val envelope = dispositionListEnvelope(
            """{"success":true,"meta":{"page":3,"limit":2,"total":5},"result":[{"id":"d"}]}"""
        )
        assertFalse(DispositionMapper.toPage(envelope, 3, DispositionMapper::toListItem).hasMore)
    }

    @Test
    fun `the incoming letter carries scans and the follow-up effect`() {
        val envelope: DispositionEnvelope<IncomingLetterDto> = dispositionGson.fromJson(
            INCOMING_LETTER_JSON,
            object : TypeToken<DispositionEnvelope<IncomingLetterDto>>() {}.type
        )
        val letter = DispositionMapper.toLetter(envelope.result!!)

        assertTrue(letter.isLoan)
        assertFalse(letter.isDataRequest)
        assertTrue(letter.needsDecision)
        assertEquals(2, letter.scans.size)
        assertEquals(DispositionFileType.PHOTO, letter.scans[0].type)
        assertEquals("scan/b.pdf", letter.scans[1].key)
    }

    @Test
    fun `recipient options keep a vacant position and mark it`() {
        val envelope: DispositionEnvelope<RecipientOptionsDto> = dispositionGson.fromJson(
            RECIPIENT_OPTIONS_JSON,
            object : TypeToken<DispositionEnvelope<RecipientOptionsDto>>() {}.type
        )
        val options = DispositionMapper.toRecipientOptions(envelope.result)

        assertEquals(2, options.positions.size)
        assertFalse(options.positions[0].isVacant)
        assertTrue(options.positions[1].isVacant)
        assertEquals("Pak Dedi", options.people.single().name)
    }

    @Test
    fun `null recipient options and roles map to empty and false`() {
        assertTrue(DispositionMapper.toRecipientOptions(null).positions.isEmpty())
        assertFalse(DispositionMapper.toRoles(null).principal)
    }

    @Test
    fun `list rows and pending letters without a letter id are dropped`() {
        val page = DispositionMapper.toPage(
            dispositionListEnvelope(DISPOSITION_LIST_JSON), 1, DispositionMapper::toNavigableListItem,
        )
        // disp-2 has no incomingLetter, so it could only open a detail screen that crashes.
        assertEquals(listOf("il-1"), page.items.map { it.letter.id })

        val letters = DispositionMapper.toPage(
            DispositionEnvelope(result = listOf(IncomingLetterDto(id = "il-1"), IncomingLetterDto(id = " "), IncomingLetterDto()), success = true),
            1,
            DispositionMapper::toNavigableLetter,
        )
        assertEquals(listOf("il-1"), letters.items.map { it.id })
    }
}
