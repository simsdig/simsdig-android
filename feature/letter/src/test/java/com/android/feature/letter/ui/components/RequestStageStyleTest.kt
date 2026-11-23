package com.android.feature.letter.ui.components

import com.android.feature.letter.domain.model.disposition.ChipTone
import com.android.feature.letter.domain.model.request.RequestStage
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestStageStyleTest {

    @Test
    fun `each stage has the tone the list and the detail agree on`() {
        val expected = mapOf(
            RequestStage.WAITING to ChipTone.NEUTRAL,
            RequestStage.IN_REVIEW to ChipTone.WARNING,
            RequestStage.REVISION to ChipTone.WARNING,
            RequestStage.ACCEPTED to ChipTone.SUCCESS,
            RequestStage.SUBMITTED to ChipTone.NEUTRAL,
            RequestStage.AWAITING_APPROVAL to ChipTone.NEUTRAL,
            RequestStage.APPROVED_AWAITING_TU to ChipTone.WARNING,
            RequestStage.PROCESSING to ChipTone.WARNING,
            RequestStage.SCHEDULED to ChipTone.INFO,
            RequestStage.RETURNED to ChipTone.WARNING,
            RequestStage.DONE to ChipTone.SUCCESS,
            RequestStage.REJECTED to ChipTone.ERROR,
            RequestStage.CANCELLED to ChipTone.NEUTRAL,
        )

        assertEquals(RequestStage.entries.toSet(), expected.keys)
        expected.forEach { (stage, tone) -> assertEquals(stage.name, tone, stage.tone()) }
    }

    @Test
    fun `the badge says the stage's own Indonesian label`() {
        assertEquals("Dikembalikan", RequestStage.RETURNED.label)
        assertEquals("Disetujui, menunggu TU", RequestStage.APPROVED_AWAITING_TU.label)
    }
}
