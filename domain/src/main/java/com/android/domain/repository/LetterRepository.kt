package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.Letter
import com.android.domain.model.letter.LetterActions
import com.android.domain.model.letter.LetterDetail
import com.android.domain.model.letter.ListRecipients
import com.android.domain.model.letter.Presigned

interface LetterRepository {

    suspend fun createLetter(
        reqLetter: CreateLetter
    ) : Resource<Letter>

    suspend fun getUserLetters(forceRefresh: Boolean = false) : Resource<List<Letter>>

    suspend fun createPresignedURl(
        reqPresigned: CreatePresigned
    ) : Resource<Presigned>

    suspend fun getListRecipients(): Resource<List<ListRecipients>>

    suspend fun getLetterDetail(
        letterId: String
    ): Resource<LetterDetail>

    suspend fun updateLetter(
        letterId: String,
        reqLetter: LetterActions
    ): Resource<Letter>

}