package com.android.feature.studentcard.domain.repository

import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardOutcome

interface StudentCardRepository {

    /**
     * Reads `GET api/student-card/me` — whether this student's card can be issued, and what is
     * standing in the way when it cannot.
     *
     * Never cached. The card is a live document: emptying one profile field locks it again
     * silently, so an answer from a minute ago is not one worth keeping.
     */
    suspend fun getEligibility(): StudentCardOutcome<StudentCardEligibility>

    /**
     * Reads `GET api/student-card/me/pdf` — the print-ready two-sided card.
     *
     * This is the real gate, not [getEligibility]: Core refuses here with the specific reason, so a
     * status this build could not decode still ends in a readable answer rather than a blank
     * screen.
     */
    suspend fun getCard(): StudentCardOutcome<StudentCardDocument>
}
