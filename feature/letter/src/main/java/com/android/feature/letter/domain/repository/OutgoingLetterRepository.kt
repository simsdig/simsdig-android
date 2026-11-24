package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.model.outgoing.SharedDocument

interface OutgoingLetterRepository {

    suspend fun getRoles(): Resource<OutgoingRoles>

    /** The TASKS view narrowed to [status], so a coordinator or the principal sees only their own queue. */
    suspend fun getTasks(
        status: OutgoingLetterStatus,
        page: Int = 1,
    ): Resource<DispositionPage<OutgoingLetterListItem>>

    /** The signed letters shared with the caller (`view=SHARED`), newest first as the server sorts them. */
    suspend fun getSharedLetters(page: Int = 1): Resource<DispositionPage<SharedDocument>>

    suspend fun getOutgoingLetter(outgoingLetterId: String): Resource<OutgoingLetterDetail>

    suspend fun review(outgoingLetterId: String, action: ReviewAction): Resource<OutgoingLetterDetail?>

    suspend fun decide(outgoingLetterId: String, action: DecisionAction): Resource<OutgoingLetterDetail?>
}
