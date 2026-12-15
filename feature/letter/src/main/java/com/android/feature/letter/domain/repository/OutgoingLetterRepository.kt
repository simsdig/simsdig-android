package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.LetterPage
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.SharedDocument

interface OutgoingLetterRepository {

    suspend fun getRoles(): Resource<OutgoingRoles>

    /** The signed letters shared with the caller (`view=SHARED`), newest first as the server sorts them. */
    suspend fun getSharedLetters(page: Int = 1): Resource<LetterPage<SharedDocument>>

    suspend fun getOutgoingLetter(outgoingLetterId: String): Resource<OutgoingLetterDetail>
}
