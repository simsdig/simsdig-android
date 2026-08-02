package com.android.feature.letter.domain.repository

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.ListRecipients

interface LetterRepository {

    suspend fun createLetter(
        reqLetter: CreateLetter
    ) : Resource<Letter>

    suspend fun getUserLetters(forceRefresh: Boolean = false) : Resource<List<Letter>>

    suspend fun getListRecipients(): Resource<List<ListRecipients>>

    suspend fun getLetterDetail(
        letterId: String
    ): Resource<LetterDetail>

    suspend fun updateLetter(
        letterId: String,
        reqLetter: LetterActions
    ): Resource<Letter>

    /** Permanently deletes a letter and every file it owned. Requires `manage:letter`. */
    suspend fun deleteLetter(
        letterId: String
    ): Resource<Unit>

}
