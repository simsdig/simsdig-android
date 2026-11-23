package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.model.disposition.RecipientOptions

/** Everything is keyed by the incoming letter id, the one the push notification carries; the disposition id is only for writes. */
interface DispositionRepository {

    suspend fun getRoles(): Resource<DispositionRoles>

    suspend fun getDispositions(
        view: DispositionListView,
        overdueOnly: Boolean = false,
        page: Int = 1,
    ): Resource<DispositionPage<DispositionListItem>>

    suspend fun getPendingLetters(page: Int = 1): Resource<DispositionPage<IncomingLetter>>

    suspend fun getIncomingLetter(incomingLetterId: String): Resource<IncomingLetter>

    suspend fun getLetterDisposition(incomingLetterId: String): Resource<DispositionView>

    /** A recipient search shorter than 3 characters returns positions only, so callers may pass null. */
    suspend fun getRecipientOptions(search: String? = null): Resource<RecipientOptions>

    suspend fun disposeLetter(
        incomingLetterId: String,
        nature: Nature?,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
        deadline: String?,
    ): Resource<Disposition>

    suspend fun forwardDisposition(
        dispositionId: String,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
    ): Resource<Disposition>

    suspend fun closeDisposition(dispositionId: String, close: CloseDisposition): Resource<Disposition>

    suspend fun commentDisposition(dispositionId: String, body: String): Resource<Disposition>
}
