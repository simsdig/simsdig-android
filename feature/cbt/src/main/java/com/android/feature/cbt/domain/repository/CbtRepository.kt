package com.android.feature.cbt.domain.repository

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam

interface CbtRepository {

    /** Exams on the current student's roster (`GET /exams/me`), newest schedule window first. */
    suspend fun getMyExams(forceRefresh: Boolean = false): Resource<List<Exam>>
}
