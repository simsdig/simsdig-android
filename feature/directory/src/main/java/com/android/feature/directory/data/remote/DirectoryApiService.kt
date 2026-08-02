package com.android.feature.directory.data.remote

import com.android.feature.directory.data.remote.dto.DirectoryListResponse
import com.android.feature.directory.data.remote.dto.DirectoryObjectResponse
import com.android.feature.directory.data.remote.dto.DirectoryPersonnelDto
import com.android.feature.directory.data.remote.dto.DirectoryStudentDto
import com.android.feature.directory.data.remote.dto.DirectoryUserDetailDto
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The three directory list endpoints. Each is gated on its own permission server-side
 * (`manage:student` / `manage:teacher` / `manage:staff`) — an operator holding one and not the
 * others gets a 403 on the endpoints they lack, which is why the tiles are gated individually too.
 *
 * Relative `api/...` paths inherit the shared base URL + bearer auth + dynamic host-rewrite from
 * the shared `named("retrofit")` Retrofit instance.
 *
 * `search` is validated at 3–100 characters server-side: a 1–2 character query is a 400, never an
 * unfiltered list, so callers must withhold it (see `DirectoryListViewModel.MIN_SEARCH_LENGTH`).
 */
interface DirectoryApiService {

    @GET("api/students")
    suspend fun getStudents(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("search") search: String? = null,
        @Query("gender") gender: String? = null,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortOrder") sortOrder: String? = null,
    ): Response<DirectoryListResponse<DirectoryStudentDto>>

    @GET("api/teachers")
    suspend fun getTeachers(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("search") search: String? = null,
        @Query("gender") gender: String? = null,
        @Query("employmentStatus") employmentStatus: String? = null,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortOrder") sortOrder: String? = null,
    ): Response<DirectoryListResponse<DirectoryPersonnelDto>>

    /** Staff queries exclude anyone holding a student profile, so the three lists never overlap. */
    @GET("api/staff")
    suspend fun getStaff(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("search") search: String? = null,
        @Query("gender") gender: String? = null,
        @Query("employmentStatus") employmentStatus: String? = null,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortOrder") sortOrder: String? = null,
    ): Response<DirectoryListResponse<DirectoryPersonnelDto>>

    /**
     * The account record plus the roles the person holds. Gated on `manage:user` (or self), which
     * the three directory permissions do **not** imply — an Operator reaches the role-scoped
     * endpoints below but 403s here, so callers must treat this one as optional.
     *
     * The profile it returns is normalized (address GeoJSON rewritten, off-enum parent values
     * coalesced to null); the role-scoped endpoints return the raw row.
     */
    @GET("api/users/{userId}")
    suspend fun getUserDetail(
        @Path("userId") userId: String,
    ): Response<DirectoryObjectResponse<DirectoryUserDetailDto>>

    @GET("api/students/{studentId}")
    suspend fun getStudentDetail(
        @Path("studentId") studentId: String,
    ): Response<DirectoryObjectResponse<JsonObject>>

    @GET("api/teachers/{teacherId}")
    suspend fun getTeacherDetail(
        @Path("teacherId") teacherId: String,
    ): Response<DirectoryObjectResponse<JsonObject>>

    @GET("api/staff/{staffId}")
    suspend fun getStaffDetail(
        @Path("staffId") staffId: String,
    ): Response<DirectoryObjectResponse<JsonObject>>

    /**
     * The one endpoint that writes the account and the role profile in a single request, gated on
     * `manage:user`. Body is `{ type, user, profile }`, and `type` is the **discriminator**: Core
     * validates with `v.variant('type', …)` rather than `v.union` so error paths survive (CR-455),
     * which means the wrong `type` fails the whole body rather than one field.
     *
     * `user` and `profile` are each optional, and every leaf inside them is a
     * [com.android.core.common.user.remote.dto.request.Patchable], so an edit that touched three
     * fields sends three keys.
     *
     * Reuses `:core:common`'s `CurrentUserRequest` — `PATCH /api/users/me` is the same schema with
     * fewer writable columns, so a second copy would only drift.
     */
    @PATCH("api/users/{userId}")
    suspend fun updateUser(
        @Path("userId") userId: String,
        @Body body: CurrentUserRequest,
    ): Response<DirectoryObjectResponse<JsonObject>>
}
