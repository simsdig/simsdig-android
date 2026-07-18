package com.android.feature.lms.data.remote

import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.LmsListResponse
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.data.remote.dto.PresignedResponseDto
import com.android.feature.lms.data.remote.dto.SubmissionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * LMS endpoints. Relative `api/...` paths inherit the shared base URL + bearer auth + dynamic
 * host-rewrite because the instance is created from the shared `named("retrofit")` Retrofit.
 */
interface LmsApiService {

    @GET("api/courses")
    suspend fun getCourses(): Response<LmsListResponse<CourseDto>>

    @GET("api/courses/{courseId}")
    suspend fun getCourseDetail(@Path("courseId") courseId: String): Response<LmsObjectResponse<CourseDto>>

    // Returns full material objects (incl. content/attachments); material detail is picked from this
    // list by id because the backend exposes no single-material GET.
    @GET("api/courses/{courseId}/materials")
    suspend fun getCourseMaterials(@Path("courseId") courseId: String): Response<LmsListResponse<MaterialDto>>

    // Backend allows PUT (mark complete) / DELETE (unmark) on this path — POST returns 405.
    @PUT("api/materials/{materialId}/completion")
    suspend fun markMaterialComplete(@Path("materialId") materialId: String): Response<Unit>

    @GET("api/courses/{courseId}/assignments")
    suspend fun getCourseAssignments(@Path("courseId") courseId: String): Response<LmsListResponse<AssignmentDto>>

    @GET("api/assignments/{assignmentId}")
    suspend fun getAssignmentDetail(@Path("assignmentId") assignmentId: String): Response<LmsObjectResponse<AssignmentDetailDto>>

    // ---- Submission write flow ----

    @POST("api/presigned")
    suspend fun createPresigned(@Body body: PresignedRequestDto): Response<PresignedResponseDto>

    @POST("api/assignments/{assignmentId}/submissions")
    suspend fun createSubmission(@Path("assignmentId") assignmentId: String): Response<LmsObjectResponse<SubmissionDto>>

    @POST("api/assignment-submissions/{submissionId}/attachments")
    suspend fun addSubmissionAttachment(
        @Path("submissionId") submissionId: String,
        @Body body: AddAttachmentRequestDto,
    ): Response<Unit>

    @POST("api/assignment-submissions/{submissionId}/submit")
    suspend fun submitSubmission(@Path("submissionId") submissionId: String): Response<Unit>
}
