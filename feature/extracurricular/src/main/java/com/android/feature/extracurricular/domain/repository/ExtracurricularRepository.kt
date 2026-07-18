package com.android.feature.extracurricular.domain.repository

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus

interface ExtracurricularRepository {
    suspend fun getExtracurriculars(forceRefresh: Boolean = false): Resource<List<Extracurricular>>
    suspend fun getExtracurricularDetail(slug: String): Resource<ExtracurricularDetail>
    suspend fun join(id: String): Resource<JoinOutcome>

    /** Current user's membership status for this club (null = not a member). Best-effort. */
    suspend fun getMembershipStatus(id: String, userId: String): Resource<MemberStatus?>
}
