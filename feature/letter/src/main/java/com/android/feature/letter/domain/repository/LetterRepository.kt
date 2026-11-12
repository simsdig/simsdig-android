package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients

interface LetterRepository {

    suspend fun createLetter(
        reqLetter: CreateLetter
    ) : Resource<Letter>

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

}
