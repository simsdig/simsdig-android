package com.android.feature.extracurricular.data.remote

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMembershipListResponse
import com.android.feature.extracurricular.data.remote.dto.MemberPayload
import com.android.feature.extracurricular.data.remote.dto.ReviewMemberPayload
import com.android.feature.extracurricular.data.remote.dto.UpdateExtracurricularPayload
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Every list route on this server defaults to `limit=10` and caps at 1000 (`PaginationQuerySchema`).
 * These screens filter in memory and have no paging, so a request that leaves the limit off loses
 * every club past the tenth without a word.
 */
private const val MAX_PAGE_LIMIT = 1000

interface ExtracurricularApiService {

    /**
     * Student catalogue of PUBLISHED clubs — the same projection as the public list plus the
     * advisor and the weekly schedules. Gated on `submit:extracurricular`.
     */
    @GET("api/extracurriculars/browse")
    suspend fun getBrowse(
        @Query("search") search: String? = null,
        @Query("sortBy") sortBy: String? = "title",
        @Query("sortOrder") sortOrder: String? = "asc",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularListResponse>

    /**
     * The advisor's own clubs, gated on `own:extracurricular` (admins holding `manage` get all of
     * them). Only a fallback: the Ekskul tile also opens for an advisor, who does not hold
     * `submit:extracurricular` and so is refused by [getBrowse].
     *
     * This is the raw record, not the browse projection, so two fields are spelled differently —
     * `image` rather than `imageUrl`, and `advisor.image` rather than `advisor.photoUrl`. Both are
     * storage keys rather than resolved URLs, which is why the DTOs accept either spelling and the
     * mapper sends whatever arrives through `Constant.getAssetUrl`.
     *
     * The unauthenticated `api/public/extracurriculars` used to serve this fallback; it is not part
     * of the app's surface in production.
     */
    @GET("api/extracurriculars")
    suspend fun getExtracurriculars(
        @Query("search") search: String? = null,
        @Query("sortBy") sortBy: String? = "title",
        @Query("sortOrder") sortOrder: String? = "asc",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularListResponse>

    /** Student detail by slug (APPROVED members only). Gated on `submit:extracurricular`. */
    @GET("api/extracurriculars/browse/{slug}")
    suspend fun getBrowseDetail(@Path("slug") slug: String): Response<ExtracurricularDetailResponse>

    /**
     * The club's own record, gated on `own:extracurricular` — the 403 fallback for
     * [getBrowseDetail], and the reason the detail screen carries an id alongside its slug.
     *
     * Keyed by id rather than slug, and the same raw-record projection as [getExtracurriculars]:
     * `image` for the cover, `advisor.image`, `programs[].image`, both of which the DTOs read under
     * either spelling.
     *
     * Its `members` are every row rather than the approved ones the browse route returns, and that
     * is what the management screen is built out of — the review queue is only visible here. The
     * pages that show a roster filter it themselves.
     *
     * `api/public/extracurriculars/{slug}` served this before; it belongs to the website.
     */
    @GET("api/extracurriculars/{id}")
    suspend fun getExtracurricularById(@Path("id") id: String): Response<ExtracurricularDetailResponse>

    /** Authenticated student requests to join. No body; current user inferred from session. */
    @POST("api/extracurriculars/{id}/join")
    suspend fun join(@Path("id") id: String): Response<ExtracurricularMemberResponse>

    /**
     * The caller's own memberships with their status — the authoritative membership source for
     * a student. Gated on `submit:extracurricular`, the same permission joining needs.
     */
    @GET("api/extracurriculars/me")
    suspend fun getMyMemberships(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularMembershipListResponse>

    // ---------- Advisor writes ----------
    //
    // All five are gated on `own:extracurricular` and then narrowed by the server to the club the
    // caller actually advises (`assertCanManage`), so holding the permission is not by itself
    // permission over *this* club — which is why the app compares `advisorId` before offering them.

    /**
     * Settles a pending application. `status` is APPROVED or REJECTED; a rejection must carry a
     * note. Rejects with 400 if the row is no longer PENDING — someone else got there first.
     */
    @POST("api/extracurriculars/{id}/members/{memberId}/review")
    suspend fun reviewMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
        @Body payload: ReviewMemberPayload,
    ): Response<ExtracurricularMemberResponse>

    /**
     * Adds a member outright, skipping the application flow — the row is created APPROVED. Used
     * here only for people with no account (a coach), described by name; adding a *user* needs an
     * id this app has no directory to look one up in.
     */
    @POST("api/extracurriculars/{id}/members")
    suspend fun addMember(
        @Path("id") id: String,
        @Body payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse>

    /** Changes a member's role or its custom label. Status is not editable here — that is `review`. */
    @PATCH("api/extracurriculars/{id}/members/{memberId}")
    suspend fun updateMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
        @Body payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse>

    /**
     * Deletes the membership row. For a rejected applicant this is also the only way to let them
     * apply again: the row survives the rejection and the unique (club, user) constraint blocks a
     * second attempt while it stands.
     */
    @DELETE("api/extracurriculars/{id}/members/{memberId}")
    suspend fun removeMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
    ): Response<ExtracurricularMemberResponse>

    /** Edits the club record. Only used here for its `schedules` and `programs` arrays. */
    @PATCH("api/extracurriculars/{id}")
    suspend fun updateExtracurricular(
        @Path("id") id: String,
        @Body payload: UpdateExtracurricularPayload,
    ): Response<ExtracurricularDetailResponse>
}
