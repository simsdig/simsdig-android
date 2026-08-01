package com.android.feature.directory.data.remote

import com.android.feature.directory.data.remote.dto.DirectoryListResponse
import com.android.feature.directory.data.remote.dto.DirectoryPersonnelDto
import com.android.feature.directory.data.remote.dto.DirectoryStudentDto
import retrofit2.Response
import retrofit2.http.GET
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
}
