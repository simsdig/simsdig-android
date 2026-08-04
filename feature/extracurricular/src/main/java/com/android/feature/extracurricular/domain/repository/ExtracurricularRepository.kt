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

    // ---------- Advisor ----------

    /**
     * The club's own record, read straight from the advisor's route with no student fallback: it
     * is the only projection that carries the review queue and the members' row ids, which every
     * write below needs.
     */
    suspend fun getManagedClub(id: String): Resource<ExtracurricularDetail>

    /** Settles a pending application. A rejection carries the reason back to the applicant. */
    suspend fun reviewMember(
        clubId: String,
        memberId: String,
        approve: Boolean,
        note: String? = null,
    ): Resource<Unit>

    /** Re-titles an existing member. [member] is resent whole because the server revalidates it. */
    suspend fun updateMemberRole(
        clubId: String,
        member: ExtracurricularMember,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit>

    /**
     * Drops the membership row. For a rejected applicant this is also what lets them apply again —
     * the row outlives the rejection and blocks a second attempt while it stands.
     */
    suspend fun removeMember(clubId: String, memberId: String): Resource<Unit>

    /** Adds someone who has no account — a coach — straight in as an approved member. */
    suspend fun addExternalMember(
        clubId: String,
        name: String,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit>

    /**
     * Saves the pembina's edits. [original] is the record the draft started from — the difference
     * between the two is what gets sent, because the server treats an absent key, an explicit null
     * and a value as three different instructions, and replaces any array it receives wholesale.
     */
    suspend fun updateClub(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit>
}
