package com.android.feature.lms.data.remote

import com.android.feature.lms.data.remote.dto.CourseActionRequestDto
import com.android.feature.lms.data.remote.dto.CourseMemberDto
import com.android.feature.lms.data.remote.dto.GradebookDto
import com.android.feature.lms.data.remote.dto.LmsListResponse
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.TeacherCourseDto
import com.android.feature.lms.data.remote.dto.TeacherCourseProgressDto
import com.android.feature.lms.data.remote.dto.UpdateCourseRequestDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Teacher-facing LMS monitoring endpoints (Milestone 1: read + export, scope `own:course`). The
 * backend scopes `GET /courses` per-role server-side — a teacher only receives courses they own or
 * co-teach, so the client never models the teacher<->course relation itself.
 */
interface TeacherLmsApiService {

    // `limit` is explicit for the same reason as the student list — see [MAX_PAGE_LIMIT].
    @GET("api/courses")
    suspend fun getCourses(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<LmsListResponse<TeacherCourseDto>>

    @GET("api/courses/{courseId}")
    suspend fun getCourseDetail(@Path("courseId") courseId: String): Response<LmsObjectResponse<TeacherCourseDto>>

    // Settings screen: edit description / cover image. 400 if the course is REQUESTED or REJECTED.
    @PATCH("api/courses/{courseId}")
    suspend fun updateCourse(
        @Path("courseId") courseId: String,
        @Body body: UpdateCourseRequestDto,
    ): Response<LmsObjectResponse<TeacherCourseDto>>

    // Settings screen: ARCHIVE/RESTORE toggle. Discriminated on `action`; this client only sends those two.
    @POST("api/courses/{courseId}/actions")
    suspend fun performCourseAction(
        @Path("courseId") courseId: String,
        @Body body: CourseActionRequestDto,
    ): Response<LmsObjectResponse<TeacherCourseDto>>

    @GET("api/courses/{courseId}/members")
    suspend fun getCourseMembers(@Path("courseId") courseId: String): Response<LmsListResponse<CourseMemberDto>>

    @GET("api/courses/{courseId}/progress")
    suspend fun getCourseProgress(@Path("courseId") courseId: String): Response<LmsObjectResponse<TeacherCourseProgressDto>>

    @GET("api/courses/{courseId}/gradebook")
    suspend fun getCourseGradebook(@Path("courseId") courseId: String): Response<LmsObjectResponse<GradebookDto>>

    @Streaming
    @GET("api/courses/{courseId}/progress/export")
    suspend fun exportProgress(
        @Path("courseId") courseId: String,
        @Query("format") format: String,
    ): Response<ResponseBody>

    @Streaming
    @GET("api/courses/{courseId}/gradebook/export")
    suspend fun exportGradebook(
        @Path("courseId") courseId: String,
        @Query("format") format: String,
    ): Response<ResponseBody>
}
