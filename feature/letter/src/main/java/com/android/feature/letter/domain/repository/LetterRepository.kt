package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.request.RequestType

interface LetterRepository {

    suspend fun createLetter(
        reqLetter: CreateLetter
    ) : Resource<Letter>

    /** The types a request may be filed under, in the server's order; inactive and REVIEW types included. */
    suspend fun getRequestTypes(): Resource<List<RequestType>>

    suspend fun getUserLetters(forceRefresh: Boolean = false) : Resource<List<Letter>>

    /** One page of candidates matching [search], searched on the server (SG-457). */
    suspend fun getListRecipients(
        search: String? = null,
        letterType: LetterType? = null
    ): Resource<List<ListRecipients>>

    suspend fun getLetterDetail(
        letterId: String
    ): Resource<LetterDetail>

    suspend fun updateLetter(
        letterId: String,
        reqLetter: LetterActions
    ): Resource<Letter>

    suspend fun deleteLetter(
        letterId: String
    ): Resource<Unit>

    /** The requests waiting for the caller's approval, oldest first. */
    suspend fun getApprovals(page: Int = 1): Resource<DispositionPage<Letter>>

    suspend fun decideRequest(
        letterId: String,
        decision: RequestDecision
    ): Resource<Unit>

}
