package com.android.feature.extracurricular.domain.repository

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.JoinOutcome

interface ExtracurricularRepository {
    suspend fun getExtracurriculars(forceRefresh: Boolean = false): Resource<List<Extracurricular>>
    /**
     * [id] is the fallback key for an advisor: the slug route is gated on `submit:extracurricular`
     * and refuses them, and the route that answers instead is keyed by id.
     */
    suspend fun getExtracurricularDetail(slug: String, id: String? = null): Resource<ExtracurricularDetail>
    suspend fun join(id: String): Resource<JoinOutcome>

    /** Every membership of the signed-in user, whatever its status. */
    suspend fun getMyMemberships(forceRefresh: Boolean = false): Resource<List<ExtracurricularMembership>>

    /** The signed-in user's membership of one club (null = never applied). */
    suspend fun getMembershipStatus(id: String): Resource<ExtracurricularMembership?>
}
