package com.android.feature.extracurricular.domain.repository

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.JoinOutcome

interface ExtracurricularRepository {
    suspend fun getExtracurriculars(forceRefresh: Boolean = false): Resource<List<Extracurricular>>
    suspend fun getExtracurricularDetail(slug: String, id: String? = null): Resource<ExtracurricularDetail>
    suspend fun join(id: String): Resource<JoinOutcome>

    suspend fun getMyMemberships(forceRefresh: Boolean = false): Resource<List<ExtracurricularMembership>>

    suspend fun getMembershipStatus(id: String): Resource<ExtracurricularMembership?>

    suspend fun getManagedClub(id: String): Resource<ExtracurricularDetail>

    suspend fun reviewMember(
        clubId: String,
        memberId: String,
        approve: Boolean,
        note: String? = null,
    ): Resource<Unit>

    suspend fun updateMemberRole(
        clubId: String,
        member: ExtracurricularMember,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit>

    suspend fun removeMember(clubId: String, memberId: String): Resource<Unit>

    suspend fun addExternalMember(
        clubId: String,
        name: String,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit>

    /** The difference between [original] and the draft is what is sent: absent, null and value are three instructions, and arrays are replaced wholesale. */
    suspend fun updateClub(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit>
}
