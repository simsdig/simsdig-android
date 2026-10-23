package com.android.feature.studentcard.domain.repository

import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardOutcome

interface StudentCardRepository {

    suspend fun getEligibility(): StudentCardOutcome<StudentCardEligibility>

    suspend fun getCard(): StudentCardOutcome<StudentCardDocument>
}
