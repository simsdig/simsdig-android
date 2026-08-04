package com.android.feature.extracurricular.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Envelopes ----------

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

// ---------- List item ----------

/** `advisor` and `schedules` are carried by `browse` only; the public list leaves them null. */
data class ExtracurricularItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("shortDescription") val shortDescription: String? = null,
    // `imageUrl` is the browse projection's resolved URL; `image` is the raw storage key the
    // advisor list (api/extracurriculars) returns straight off the record. Reading only the first
    // spelling left every card on that list with no image at all, silently — the field is nullable,
    // so a missing one looks exactly like a club that has none.
    @field:SerializedName(value = "imageUrl", alternate = ["image"]) val imageUrl: String? = null,
    @field:SerializedName("advisor") val advisor: AdvisorDto? = null,
    @field:SerializedName("schedules") val schedules: List<ScheduleDto?>? = null,
)

// ---------- Detail ----------

data class ExtracurricularDetailDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("shortDescription") val shortDescription: String? = null,
    @field:SerializedName("contentHtml") val contentHtml: String? = null,
    @field:SerializedName("visionHtml") val visionHtml: String? = null,
    @field:SerializedName("missionHtml") val missionHtml: String? = null,
    // Two spellings for the same value — see ExtracurricularItemDto.
    @field:SerializedName(value = "imageUrl", alternate = ["image"]) val imageUrl: String? = null,
    @field:SerializedName("registrationUrl") val registrationUrl: String? = null,
    @field:SerializedName("contactPhone") val contactPhone: String? = null,
    @field:SerializedName("contactEmail") val contactEmail: String? = null,
    @field:SerializedName("instagramUrl") val instagramUrl: String? = null,
    @field:SerializedName("whatsappUrl") val whatsappUrl: String? = null,
    @field:SerializedName("youtubeUrl") val youtubeUrl: String? = null,
    @field:SerializedName("facebookUrl") val facebookUrl: String? = null,
    @field:SerializedName("advisor") val advisor: AdvisorDto? = null,
    @field:SerializedName("members") val members: List<MemberDto?>? = null,
    @field:SerializedName("schedules") val schedules: List<ScheduleDto?>? = null,
    @field:SerializedName("programs") val programs: List<ProgramDto?>? = null,
    @field:SerializedName("faqs") val faqs: List<FaqDto?>? = null,
)

data class AdvisorDto(
    @field:SerializedName("name") val name: String? = null,
    // Same two spellings as the club image above, for the same reason.
    @field:SerializedName(value = "photoUrl", alternate = ["image"]) val photoUrl: String? = null,
)

data class MemberDto(
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("role") val role: String? = null,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
    @field:SerializedName(value = "photoUrl", alternate = ["photo"]) val photoUrl: String? = null,
    /**
     * Only the raw record carries it: the browse and public routes return approved members and
     * nothing else, so an absent status means "already filtered", not "unknown".
     */
    @field:SerializedName("status") val status: String? = null,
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

// ---------- Join member result ----------

data class ExtracurricularMemberDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("role") val role: String? = null,
)

// ---------- My memberships (GET api/extracurriculars/me) ----------

data class ExtracurricularMembershipListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: MetaDto? = null,
    @field:SerializedName("result") val result: List<MembershipItemDto?>? = null,
)

/** One membership row. `id` is the membership, not the club — the club is nested. */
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
