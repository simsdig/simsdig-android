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

    /**
     * Staff queries exclude anyone holding a student profile, so the three lists never overlap.
     */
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

    @PATCH("api/users/{userId}")
    suspend fun updateUser(
        @Path("userId") userId: String,
        @Body body: CurrentUserRequest,
    ): Response<DirectoryObjectResponse<JsonObject>>
}
