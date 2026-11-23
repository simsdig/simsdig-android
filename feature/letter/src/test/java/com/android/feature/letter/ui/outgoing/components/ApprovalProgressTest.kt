package com.android.feature.letter.ui.outgoing.components

import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.android.feature.letter.ui.outgoing.components.StepState.CURRENT
import com.android.feature.letter.ui.outgoing.components.StepState.DONE
import com.android.feature.letter.ui.outgoing.components.StepState.REJECTED
import com.android.feature.letter.ui.outgoing.components.StepState.RETURNED
import com.android.feature.letter.ui.outgoing.components.StepState.UPCOMING

class ApprovalProgressTest {

    @Test
    fun `a draft waiting for review is on the coordinator step`() {
        assertEquals(
            listOf(DONE, CURRENT, UPCOMING, UPCOMING, UPCOMING),
            approvalStepStates(OutgoingLetterStatus.AWAITING_REVIEW),
        )
    }

    @Test
    fun `a return stops on the step that returned it`() {
        assertEquals(
            listOf(DONE, RETURNED, UPCOMING, UPCOMING, UPCOMING),
            approvalStepStates(OutgoingLetterStatus.RETURNED_BY_COORDINATOR),
        )
        assertEquals(
            listOf(DONE, DONE, RETURNED, UPCOMING, UPCOMING),
            approvalStepStates(OutgoingLetterStatus.RETURNED_BY_PRINCIPAL),
        )
    }

    @Test
    fun `a rejection stops on the principal step`() {
        assertEquals(
            listOf(DONE, DONE, REJECTED, UPCOMING, UPCOMING),
            approvalStepStates(OutgoingLetterStatus.REJECTED),
        )
    }

    @Test
    fun `approved and awaiting signature share the numbering step`() {
        val expected = listOf(DONE, DONE, DONE, CURRENT, UPCOMING)
        assertEquals(expected, approvalStepStates(OutgoingLetterStatus.APPROVED))
        assertEquals(expected, approvalStepStates(OutgoingLetterStatus.AWAITING_SIGNATURE))
    }

    @Test
    fun `a completed letter has every step done and a cancelled one has no position`() {
        assertEquals(List(5) { DONE }, approvalStepStates(OutgoingLetterStatus.COMPLETED))
        assertTrue(approvalStepStates(OutgoingLetterStatus.CANCELLED).isEmpty())
        assertEquals(CURRENT, approvalStepStates(OutgoingLetterStatus.DRAFT).first())
    }
}
