package com.android.feature.extracurricular.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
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
    /**
     * DRAFT or PUBLISHED, and raw record only — the student catalogue is filtered to PUBLISHED, so
     * it has no reason to say. A pembina's own list is not filtered, which is the only place an
     * unpublished club is visible at all.
     */
    @field:SerializedName("status") val status: String? = null,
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
    /**
     * Raw record only. The one field that says whose club this is, and so whether the reader may
     * manage it — the browse projection folds the advisor down to a name and a photo.
     */
    @field:SerializedName("advisorId") val advisorId: String? = null,
    /** DRAFT or PUBLISHED — raw record only, and what the publish switch reads. */
    @field:SerializedName("status") val status: String? = null,
    @field:SerializedName("members") val members: List<MemberDto?>? = null,
    @field:SerializedName("schedules") val schedules: List<ScheduleDto?>? = null,
    @field:SerializedName("programs") val programs: List<ProgramDto?>? = null,
    @field:SerializedName("faqs") val faqs: List<FaqDto?>? = null,
)

data class AdvisorDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    // Same two spellings as the club image above, for the same reason.
    @field:SerializedName(value = "photoUrl", alternate = ["image"]) val photoUrl: String? = null,
)

data class MemberDto(
    /** The membership row's own id — the key every management write is addressed to. Raw record only. */
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("userId") val userId: String? = null,
    /**
     * The account behind the row, when there is one. `name`/`photo` are the *override* columns,
     * filled in only for an external member (a coach who has no account); for a student who applied
     * through the app both are null and the real name lives here. The browse projection already
     * coalesces the two, which is why this is the raw record's field alone.
     */
    @field:SerializedName("user") val user: MemberUserDto? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("role") val role: String? = null,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
    @field:SerializedName(value = "photoUrl", alternate = ["photo"]) val photoUrl: String? = null,
    /**
     * Only the raw record carries it: the browse and public routes return approved members and
     * nothing else, so an absent status means "already filtered", not "unknown".
     */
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

// ---------- Advisor writes ----------

/**
 * Body of both `POST .../members` and `PATCH .../members/{memberId}` — the server validates the two
 * with the same schema, so an edit has to resend [role] and one of [userId]/[name] even when it only
 * means to change the label. Null fields are omitted by Gson, which is what the schema wants:
 * every optional is `v.optional`, and valibot's `optional` accepts an absent key, not an explicit
 * null.
 */
data class MemberPayload(
    @field:SerializedName("userId") val userId: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("role") val role: String,
    @field:SerializedName("roleLabel") val roleLabel: String? = null,
)

/** Body of `POST .../members/{memberId}/review`. [note] is required when rejecting. */
data class ReviewMemberPayload(
    @field:SerializedName("status") val status: String,
    @field:SerializedName("note") val note: String? = null,
)

/**
 * Partial body of `PATCH api/extracurriculars/{id}`. Only what changed is sent: every array the
 * server receives is replaced wholesale (`deleteMany` + `create`), so sending one that did not
 * change is a needless rewrite — and for `programs` a destructive one, see
 * [ExtracurricularProgramPayload].
 *
 * The optional scalars are [Patchable] rather than plain nullable strings, and the body implements
 * [PatchableBody] so the shared Gson honours that: the server distinguishes an absent key (leave
 * it alone) from an explicit null (clear it), and a plain null would be dropped, leaving no way to
 * erase a phone number or a social link at all.
 *
 * `content`/`contentHtml` and the vision/mission pair are deliberately absent. They are stored
 * twice — as sanitized HTML and as the rich-text document the web editor reads — and this app has
 * no rich-text editor to keep the two in step, so it shows them and does not touch them.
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

/**
 * [image] is a **storage key**, never a resolved URL — the server stores it verbatim and prefixes
 * the CDN host on the way out, so sending back the URL the record handed us would produce
 * `https://cdn/https://cdn/...`. That is why the domain program keeps the raw key beside the URL.
 */
data class ExtracurricularProgramPayload(
    @field:SerializedName("title") val title: String,
    @field:SerializedName("description") val description: String? = null,
    @field:SerializedName("image") val image: String? = null,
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
