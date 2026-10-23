package com.android.feature.classroster.data.remote

import com.android.feature.classroster.data.remote.dto.AssignStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.AssignStudentsResultDto
import com.android.feature.classroster.data.remote.dto.AvailableStudentDto
import com.android.feature.classroster.data.remote.dto.ClassDetailDto
import com.android.feature.classroster.data.remote.dto.ClassDto
import com.android.feature.classroster.data.remote.dto.ClassRosterListResponse
import com.android.feature.classroster.data.remote.dto.ClassRosterObjectResponse
import com.android.feature.classroster.data.remote.dto.MoveStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.MoveStudentsResultDto
import com.android.feature.classroster.data.remote.dto.UnassignStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.UnassignStudentsResultDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ClassRosterApiService {

    @GET("api/classes")
    suspend fun getClasses(
        @Query("limit") limit: Int = 100,
        @Query("page") page: Int = 1,
        @Query("search") search: String? = null,
        @Query("academicYear") academicYear: String? = null,
        @Query("grade") grade: Int? = null,
    ): Response<ClassRosterListResponse<ClassDto>>

    @GET("api/classes/academic-years")
    suspend fun getAcademicYears(): Response<ClassRosterListResponse<String>>

    @GET("api/classes/{classId}")
    suspend fun getClassDetail(@Path("classId") classId: String): Response<ClassRosterObjectResponse<ClassDetailDto>>

    @GET("api/classes/{classId}/available-students")
    suspend fun getAvailableStudents(
        @Path("classId") classId: String,
        @Query("search") search: String? = null,
    ): Response<ClassRosterListResponse<AvailableStudentDto>>

    @POST("api/classes/{classId}/students")
    suspend fun assignStudents(
        @Path("classId") classId: String,
        @Body body: AssignStudentsRequestDto,
    ): Response<ClassRosterObjectResponse<AssignStudentsResultDto>>

    @POST("api/classes/{classId}/students/move")
    suspend fun moveStudents(
        @Path("classId") classId: String,
        @Body body: MoveStudentsRequestDto,
    ): Response<ClassRosterObjectResponse<MoveStudentsResultDto>>

    @POST("api/classes/{classId}/students/unassign")
    suspend fun unassignStudents(
        @Path("classId") classId: String,
        @Body body: UnassignStudentsRequestDto,
    ): Response<ClassRosterObjectResponse<UnassignStudentsResultDto>>
}
