package com.android.feature.extracurricular.data.remote

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMembershipListResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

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
        @Query("limit") limit: Int? = 100,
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
        @Query("limit") limit: Int? = 100,
    ): Response<ExtracurricularListResponse>

    /** Student detail by slug (APPROVED members only). Gated on `submit:extracurricular`. */
    @GET("api/extracurriculars/browse/{slug}")
    suspend fun getBrowseDetail(@Path("slug") slug: String): Response<ExtracurricularDetailResponse>

    /**
     * The club's own record, gated on `own:extracurricular` — the 403 fallback for
     * [getBrowseDetail], and the reason the detail screen carries an id alongside its slug.
     *
     * Keyed by id rather than slug, and the same raw-record projection as [getExtracurriculars]:
     * `image` for the cover, `advisor.image`, `programs[].image`, and members that are not filtered
     * to the approved ones the browse route returns. The DTOs read both spellings and drop the
     * members still awaiting review.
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
        @Query("limit") limit: Int? = 200,
    ): Response<ExtracurricularMembershipListResponse>
}
