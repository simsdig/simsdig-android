package com.android.feature.extracurricular.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
import com.google.gson.annotations.SerializedName

data class ExtracurricularListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: MetaDto? = null,
    @field:SerializedName("result") val result: List<ExtracurricularItemDto>? = null,
)

data class ExtracurricularDetailResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: ExtracurricularDetailDto? = null,
)

data class ExtracurricularMemberResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: ExtracurricularMemberDto? = null,
)

data class MetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

data class ExtracurricularItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("shortDescription") val shortDescription: String? = null,
    @field:SerializedName(value = "imageUrl", alternate = ["image"]) val imageUrl: String? = null,
    @field:SerializedName("advisor") val advisor: AdvisorDto? = null,
    @field:SerializedName("schedules") val schedules: List<ScheduleDto?>? = null,
    @field:SerializedName("status") val status: String? = null,
)

data class ExtracurricularDetailDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("shortDescription") val shortDescription: String? = null,
    @field:SerializedName("contentHtml") val contentHtml: String? = null,
    @field:SerializedName("visionHtml") val visionHtml: String? = null,
    @field:SerializedName("missionHtml") val missionHtml: String? = null,
    @field:SerializedName(value = "imageUrl", alternate = ["image"]) val imageUrl: String? = null,
    @field:SerializedName("registrationUrl") val registrationUrl: String? = null,
    @field:SerializedName("contactPhone") val contactPhone: String? = null,
    @field:SerializedName("contactEmail") val contactEmail: String? = null,
    @field:SerializedName("instagramUrl") val instagramUrl: String? = null,
    @field:SerializedName("whatsappUrl") val whatsappUrl: String? = null,
    @field:SerializedName("youtubeUrl") val youtubeUrl: String? = null,
    @field:SerializedName("facebookUrl") val facebookUrl: String? = null,
    @field:SerializedName("advisor") val advisor: AdvisorDto? = null,
    @field:SerializedName("advisorId") val advisorId: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("members") val members: List<MemberDto?>? = null,
    @field:SerializedName("schedules") val schedules: List<ScheduleDto?>? = null,
    @field:SerializedName("programs") val programs: List<ProgramDto?>? = null,
    @field:SerializedName("faqs") val faqs: List<FaqDto?>? = null,
)

data class AdvisorDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName(value = "photoUrl", alternate = ["image"]) val photoUrl: String? = null,
)

data class MemberDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("userId") val userId: String? = null,
    @field:SerializedName("user") val user: MemberUserDto? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("role") val role: String? = null,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
    @field:SerializedName(value = "photoUrl", alternate = ["photo"]) val photoUrl: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("rejectionNote") val rejectionNote: String? = null,
)

data class MemberUserDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("image") val image: String? = null,
)

data class ScheduleDto(
    @field:SerializedName("dayOfWeek") val dayOfWeek: Int? = null,
    @field:SerializedName("startTime") val startTime: String? = null,
    @field:SerializedName("endTime") val endTime: String? = null,
    @field:SerializedName("location") val location: String? = null,
)

data class ProgramDto(
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName(value = "imageUrl", alternate = ["image"]) val imageUrl: String? = null,
)

data class FaqDto(
    @field:SerializedName("question") val question: String? = null,
    @field:SerializedName("answer") val answer: String? = null,
)

data class ExtracurricularMemberDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("role") val role: String? = null,
)

data class ExtracurricularMembershipListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: MetaDto? = null,
    @field:SerializedName("result") val result: List<MembershipItemDto?>? = null,
)

/** The server validates POST and PATCH with one schema: an edit must resend role and one of userId/name. Nulls are omitted (valibot `optional` rejects explicit null). */
data class MemberPayload(
    @field:SerializedName("userId") val userId: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("role") val role: String,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
)

data class ReviewMemberPayload(
    @field:SerializedName("status") val status: String,
    @field:SerializedName("note") val note: String? = null,
)

/**
 * Only changes are sent: arrays are replaced wholesale server-side. Patchable separates absent from explicit null.
 * content/vision/mission are untouched: stored as HTML plus a rich-text document, and the app has no editor.
 */
data class UpdateExtracurricularPayload(
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("shortDescription") val shortDescription: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("image") val image: Patchable<String> = Patchable.Unset,
    @field:SerializedName("registrationUrl") val registrationUrl: Patchable<String> = Patchable.Unset,
    @field:SerializedName("contactPhone") val contactPhone: Patchable<String> = Patchable.Unset,
    @field:SerializedName("contactEmail") val contactEmail: Patchable<String> = Patchable.Unset,
    @field:SerializedName("instagramUrl") val instagramUrl: Patchable<String> = Patchable.Unset,
    @field:SerializedName("whatsappUrl") val whatsappUrl: Patchable<String> = Patchable.Unset,
    @field:SerializedName("youtubeUrl") val youtubeUrl: Patchable<String> = Patchable.Unset,
    @field:SerializedName("facebookUrl") val facebookUrl: Patchable<String> = Patchable.Unset,
    @field:SerializedName("schedules") val schedules: List<ExtracurricularSchedulePayload>? = null,
    @field:SerializedName("programs") val programs: List<ExtracurricularProgramPayload>? = null,
    @field:SerializedName("faqs") val faqs: List<ExtracurricularFaqPayload>? = null,
) : PatchableBody

data class ExtracurricularFaqPayload(
    @field:SerializedName("question") val question: String,
    @field:SerializedName("answer") val answer: String,
)

data class ExtracurricularSchedulePayload(
    @field:SerializedName("dayOfWeek") val dayOfWeek: Int,
    @field:SerializedName("startTime") val startTime: String,
    @field:SerializedName("endTime") val endTime: String,
    @field:SerializedName("location") val location: String? = null,
)

/** [image] is a storage key, never a URL: the server prefixes the CDN host, so a URL would be doubled. */
data class ExtracurricularProgramPayload(
    @field:SerializedName("title") val title: String,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("image") val image: String? = null,
)

data class MembershipItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("role") val role: String? = null,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
    @field:SerializedName("rejectionNote") val rejectionNote: String? = null,
    @field:SerializedName("reviewedAt") val reviewedAt: String? = null,
    @field:SerializedName("joinedAt") val joinedAt: String? = null,
    @field:SerializedName("extracurricular") val extracurricular: ExtracurricularItemDto? = null,
)
