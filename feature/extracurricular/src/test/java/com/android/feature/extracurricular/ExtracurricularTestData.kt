package com.android.feature.extracurricular

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailDto
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularItemDto
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberDto
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMembershipListResponse
import com.android.feature.extracurricular.data.remote.dto.MemberPayload
import com.android.feature.extracurricular.data.remote.dto.MembershipItemDto
import com.android.feature.extracurricular.data.remote.dto.ReviewMemberPayload
import com.android.feature.extracurricular.data.remote.dto.UpdateExtracurricularPayload
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularFaq
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

// ---- Effects -----------------------------------------------------------------------------------

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * All three ViewModels here expose their effects over a rendezvous `Channel`, so `trySend` drops the
 * effect unless a receiver is already suspended on it: the collector has to be running *before* the
 * intent is called, and it has to be unconfined, or the emission and the assertion never meet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * `runTest`, plus the cleanup a ViewModel whose `init` subscribes to a never-ending flow makes
 * mandatory.
 *
 * [ExtracurricularListViewModel][com.android.feature.extracurricular.ui.list.ExtracurricularListViewModel]
 * collects the DataStore-backed join outcomes for as long as it lives, in a `viewModelScope` that is
 * not a child of the test's scope. Cancelling it is what a cleared ViewModel does anyway, and it
 * keeps a leaked collector from outliving the test that started it.
 */
fun clubTest(built: List<ViewModel>, body: suspend TestScope.() -> Unit) = runTest {
    try {
        body()
    } finally {
        built.forEach { it.viewModelScope.cancel() }
    }
}

// ---- Domain fixtures ---------------------------------------------------------------------------

const val CLUB_ID = "club-1"
const val CLUB_SLUG = "basket"
const val USER_ID = "user-1"
const val ADVISOR_ID = "advisor-1"

fun schedule(
    dayOfWeek: Int = 1,
    startTime: String = "15:00",
    endTime: String = "17:00",
    location: String? = "GOR",
) = ExtracurricularSchedule(
    dayOfWeek = dayOfWeek,
    dayLabel = ExtracurricularSchedule.dayLabel(dayOfWeek),
    startTime = startTime,
    endTime = endTime,
    location = location,
)

fun program(
    title: String = "Latihan rutin",
    description: String? = "Setiap Senin",
    imageUrl: String? = "https://cdn01-sgp.janjianaja.net/core/extracurricular/latihan.webp",
    imageKey: String? = "core/extracurricular/latihan.webp",
) = ExtracurricularProgram(
    title = title,
    description = description,
    imageUrl = imageUrl,
    imageKey = imageKey,
)

fun faq(
    question: String = "Boleh ikut dari kelas berapa?",
    answer: String = "Kelas X sampai XII.",
) = ExtracurricularFaq(question = question, answer = answer)

fun member(
    id: String? = "member-1",
    userId: String? = "user-9",
    name: String = "Budi",
    role: ExtracurricularRole = ExtracurricularRole.MEMBER,
    roleLabel: String? = null,
    status: MemberStatus = MemberStatus.PENDING,
    rejectionNote: String? = null,
) = ExtracurricularMember(
    id = id,
    userId = userId,
    name = name,
    role = role,
    roleLabel = roleLabel,
    photoUrl = null,
    status = status,
    rejectionNote = rejectionNote,
)

/**
 * The advisor's own projection of a club: the only one that carries [ExtracurricularDetail.advisorId],
 * the members' row ids and the storage keys the save writes back.
 */
fun club(
    id: String = CLUB_ID,
    slug: String = CLUB_SLUG,
    title: String = "Basket",
    shortDescription: String = "Klub basket sekolah",
    imageUrl: String? = "https://cdn01-sgp.janjianaja.net/core/extracurricular/basket.webp",
    imageKey: String? = "core/extracurricular/basket.webp",
    isPublished: Boolean = true,
    registrationUrl: String? = null,
    contactPhone: String? = "08120000000",
    contactEmail: String? = "basket@sman1samarinda.sch.id",
    instagramUrl: String? = null,
    whatsappUrl: String? = null,
    youtubeUrl: String? = null,
    facebookUrl: String? = null,
    advisorId: String? = ADVISOR_ID,
    advisorName: String = "Pak Budi",
    schedules: List<ExtracurricularSchedule> = listOf(schedule()),
    programs: List<ExtracurricularProgram> = listOf(program()),
    members: List<ExtracurricularMember> = listOf(member()),
    faqs: List<ExtracurricularFaq> = listOf(faq()),
) = ExtracurricularDetail(
    id = id,
    slug = slug,
    title = title,
    shortDescription = shortDescription,
    contentHtml = "<p>Tentang</p>",
    visionHtml = null,
    missionHtml = null,
    imageUrl = imageUrl,
    imageKey = imageKey,
    isPublished = isPublished,
    registrationUrl = registrationUrl,
    contactPhone = contactPhone,
    contactEmail = contactEmail,
    instagramUrl = instagramUrl,
    whatsappUrl = whatsappUrl,
    youtubeUrl = youtubeUrl,
    facebookUrl = facebookUrl,
    advisorId = advisorId,
    advisorName = advisorName,
    advisorPhotoUrl = null,
    schedules = schedules,
    programs = programs,
    members = members,
    faqs = faqs,
)

fun listItem(
    id: String = CLUB_ID,
    slug: String = CLUB_SLUG,
    title: String = "Basket",
    shortDescription: String = "Klub basket sekolah",
    isDraft: Boolean = false,
) = Extracurricular(
    id = id,
    slug = slug,
    title = title,
    shortDescription = shortDescription,
    imageUrl = null,
    isDraft = isDraft,
)

fun membership(
    extracurricularId: String = CLUB_ID,
    status: MemberStatus = MemberStatus.PENDING,
    rejectionNote: String? = null,
) = ExtracurricularMembership(
    extracurricularId = extracurricularId,
    status = status,
    rejectionNote = rejectionNote,
)

fun draftOf(detail: ExtracurricularDetail = club()): ExtracurricularDraft =
    ExtracurricularDraft.from(detail)

// ---- DTO fixtures ------------------------------------------------------------------------------

fun itemDto(
    id: String = CLUB_ID,
    slug: String = CLUB_SLUG,
    title: String = "Basket",
    status: String? = null,
) = ExtracurricularItemDto(
    id = id,
    slug = slug,
    title = title,
    shortDescription = "Klub basket sekolah",
    status = status,
)

fun listBody(vararg items: ExtracurricularItemDto) = ExtracurricularListResponse(
    success = true,
    result = items.toList(),
)

fun detailDto(
    id: String = CLUB_ID,
    slug: String = CLUB_SLUG,
    title: String = "Basket",
    status: String? = "PUBLISHED",
) = ExtracurricularDetailDto(
    id = id,
    slug = slug,
    title = title,
    shortDescription = "Klub basket sekolah",
    status = status,
)

fun detailBody(dto: ExtracurricularDetailDto? = detailDto()) =
    ExtracurricularDetailResponse(success = true, result = dto)

fun memberBody(status: String? = "PENDING") = ExtracurricularMemberResponse(
    success = true,
    result = ExtracurricularMemberDto(id = "member-1", status = status, role = "MEMBER"),
)

fun membershipBody(vararg rows: MembershipItemDto) = ExtracurricularMembershipListResponse(
    success = true,
    result = rows.toList(),
)

fun membershipDto(
    clubId: String = CLUB_ID,
    status: String = "PENDING",
    rejectionNote: String? = null,
) = MembershipItemDto(
    id = "membership-1",
    status = status,
    rejectionNote = rejectionNote,
    extracurricular = itemDto(id = clubId),
)

// ---- Retrofit helpers --------------------------------------------------------------------------

fun <T> ok(body: T?): Response<T> = Response.success(body)

fun <T> okWith(code: Int, body: T?): Response<T> = Response.success(code, body)

fun <T> httpError(code: Int, body: String = ""): Response<T> =
    Response.error(code, body.toResponseBody("application/json".toMediaTypeOrNull()))

// ---- Fake API service --------------------------------------------------------------------------

/**
 * Answers every route from a settable lambda and records what was asked, so a repository test states
 * what the server said and then asserts what actually travelled — which route was chosen, how many
 * times it was called (the reads retry three times, the writes do not) and what the body carried.
 */
class FakeExtracurricularApiService : ExtracurricularApiService {

    /** Route names in call order, so a test can pin *which* surface answered and in what order. */
    val calls = mutableListOf<String>()

    var browseAnswer: () -> Response<ExtracurricularListResponse> = { ok(listBody(itemDto())) }
    var advisorListAnswer: () -> Response<ExtracurricularListResponse> = { ok(listBody(itemDto())) }
    var browseDetailAnswer: (String) -> Response<ExtracurricularDetailResponse> = { ok(detailBody()) }
    var byIdAnswer: (String) -> Response<ExtracurricularDetailResponse> = { ok(detailBody()) }
    var joinAnswer: (String) -> Response<ExtracurricularMemberResponse> = { ok(memberBody()) }
    var membershipsAnswer: () -> Response<ExtracurricularMembershipListResponse> =
        { ok(membershipBody(membershipDto())) }
    var reviewAnswer: () -> Response<ExtracurricularMemberResponse> = { ok(memberBody()) }
    var addMemberAnswer: () -> Response<ExtracurricularMemberResponse> = { ok(memberBody()) }
    var updateMemberAnswer: () -> Response<ExtracurricularMemberResponse> = { ok(memberBody()) }
    var removeMemberAnswer: () -> Response<ExtracurricularMemberResponse> = { ok(memberBody()) }
    var updateClubAnswer: () -> Response<ExtracurricularDetailResponse> = { ok(detailBody()) }

    val reviewPayloads = mutableListOf<ReviewMemberPayload>()
    val memberPayloads = mutableListOf<MemberPayload>()
    val clubPayloads = mutableListOf<UpdateExtracurricularPayload>()

    fun countOf(route: String): Int = calls.count { it == route }

    override suspend fun getBrowse(
        search: String?,
        sortBy: String?,
        sortOrder: String?,
        page: Int,
        limit: Int,
    ): Response<ExtracurricularListResponse> {
        calls += "browse"
        return browseAnswer()
    }

    override suspend fun getExtracurriculars(
        search: String?,
        sortBy: String?,
        sortOrder: String?,
        page: Int,
        limit: Int,
    ): Response<ExtracurricularListResponse> {
        calls += "records"
        return advisorListAnswer()
    }

    override suspend fun getBrowseDetail(slug: String): Response<ExtracurricularDetailResponse> {
        calls += "browseDetail"
        return browseDetailAnswer(slug)
    }

    override suspend fun getExtracurricularById(id: String): Response<ExtracurricularDetailResponse> {
        calls += "byId"
        return byIdAnswer(id)
    }

    override suspend fun join(id: String): Response<ExtracurricularMemberResponse> {
        calls += "join"
        return joinAnswer(id)
    }

    override suspend fun getMyMemberships(
        page: Int,
        limit: Int,
    ): Response<ExtracurricularMembershipListResponse> {
        calls += "me"
        return membershipsAnswer()
    }

    override suspend fun reviewMember(
        id: String,
        memberId: String,
        payload: ReviewMemberPayload,
    ): Response<ExtracurricularMemberResponse> {
        calls += "review"
        reviewPayloads += payload
        return reviewAnswer()
    }

    override suspend fun addMember(
        id: String,
        payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse> {
        calls += "addMember"
        memberPayloads += payload
        return addMemberAnswer()
    }

    override suspend fun updateMember(
        id: String,
        memberId: String,
        payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse> {
        calls += "updateMember"
        memberPayloads += payload
        return updateMemberAnswer()
    }

    override suspend fun removeMember(
        id: String,
        memberId: String,
    ): Response<ExtracurricularMemberResponse> {
        calls += "removeMember"
        return removeMemberAnswer()
    }

    override suspend fun updateExtracurricular(
        id: String,
        payload: UpdateExtracurricularPayload,
    ): Response<ExtracurricularDetailResponse> {
        calls += "updateClub"
        clubPayloads += payload
        return updateClubAnswer()
    }
}

// ---- Fake repository ---------------------------------------------------------------------------

data class ReviewCall(val clubId: String, val memberId: String, val approve: Boolean, val note: String?)
data class RoleCall(
    val clubId: String,
    val member: ExtracurricularMember,
    val role: ExtracurricularRole,
    val roleLabel: String?,
)

data class AddMemberCall(
    val clubId: String,
    val name: String,
    val role: ExtracurricularRole,
    val roleLabel: String?,
)

data class UpdateClubCall(
    val clubId: String,
    val original: ExtracurricularDetail,
    val draft: ExtracurricularDraft,
)

/**
 * Records every call and answers from a settable lambda.
 *
 * The two gates are the point of it. Every write in the manage screen ends in a refetch and only
 * releases its busy flag once that has landed, and the detail screen shows a recorded membership
 * before the network answers — neither can be told apart from "released immediately" unless the read
 * can be held open on purpose.
 */
class FakeExtracurricularRepository : ExtracurricularRepository {

    val listCalls = mutableListOf<Boolean>()
    var listAnswer: () -> Resource<List<Extracurricular>> = { Resource.Success(listOf(listItem())) }

    val detailCalls = mutableListOf<Pair<String, String?>>()
    var detailAnswer: () -> Resource<ExtracurricularDetail> = { Resource.Success(club()) }

    val joinCalls = mutableListOf<String>()
    var joinAnswer: () -> Resource<JoinOutcome> =
        { Resource.Success(JoinOutcome.Applied(MemberStatus.PENDING)) }

    val membershipsCalls = mutableListOf<Boolean>()
    var membershipsAnswer: () -> Resource<List<ExtracurricularMembership>> =
        { Resource.Success(emptyList()) }

    val membershipStatusCalls = mutableListOf<String>()
    var membershipStatusAnswer: () -> Resource<ExtracurricularMembership?> = { Resource.Success(null) }

    /** Held open to pin the moment *before* the server's membership answer lands. */
    var membershipStatusGate: CompletableDeferred<Unit>? = null

    val managedCalls = mutableListOf<String>()
    var managedAnswer: () -> Resource<ExtracurricularDetail> = { Resource.Success(club()) }

    /** Held open to pin a write whose refetch has not returned yet. */
    var managedGate: CompletableDeferred<Unit>? = null

    val reviewCalls = mutableListOf<ReviewCall>()
    var reviewAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    val roleCalls = mutableListOf<RoleCall>()
    var roleAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    val removeCalls = mutableListOf<Pair<String, String>>()
    var removeAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    val addCalls = mutableListOf<AddMemberCall>()
    var addAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    val updateClubCalls = mutableListOf<UpdateClubCall>()
    var updateClubAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    override suspend fun getExtracurriculars(forceRefresh: Boolean): Resource<List<Extracurricular>> {
        listCalls += forceRefresh
        return listAnswer()
    }

    override suspend fun getExtracurricularDetail(
        slug: String,
        id: String?,
    ): Resource<ExtracurricularDetail> {
        detailCalls += slug to id
        return detailAnswer()
    }

    override suspend fun join(id: String): Resource<JoinOutcome> {
        joinCalls += id
        return joinAnswer()
    }

    override suspend fun getMyMemberships(
        forceRefresh: Boolean,
    ): Resource<List<ExtracurricularMembership>> {
        membershipsCalls += forceRefresh
        return membershipsAnswer()
    }

    override suspend fun getMembershipStatus(id: String): Resource<ExtracurricularMembership?> {
        membershipStatusCalls += id
        membershipStatusGate?.await()
        return membershipStatusAnswer()
    }

    override suspend fun getManagedClub(id: String): Resource<ExtracurricularDetail> {
        managedCalls += id
        managedGate?.await()
        return managedAnswer()
    }

    override suspend fun reviewMember(
        clubId: String,
        memberId: String,
        approve: Boolean,
        note: String?,
    ): Resource<Unit> {
        reviewCalls += ReviewCall(clubId, memberId, approve, note)
        return reviewAnswer()
    }

    override suspend fun updateMemberRole(
        clubId: String,
        member: ExtracurricularMember,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> {
        roleCalls += RoleCall(clubId, member, role, roleLabel)
        return roleAnswer()
    }

    override suspend fun removeMember(clubId: String, memberId: String): Resource<Unit> {
        removeCalls += clubId to memberId
        return removeAnswer()
    }

    override suspend fun addExternalMember(
        clubId: String,
        name: String,
        role: ExtracurricularRole,
        roleLabel: String?,
    ): Resource<Unit> {
        addCalls += AddMemberCall(clubId, name, role, roleLabel)
        return addAnswer()
    }

    override suspend fun updateClub(
        clubId: String,
        original: ExtracurricularDetail,
        draft: ExtracurricularDraft,
    ): Resource<Unit> {
        updateClubCalls += UpdateClubCall(clubId, original, draft)
        return updateClubAnswer()
    }
}

// ---- Shared core fakes -------------------------------------------------------------------------

fun userInfo(id: String = USER_ID) = UserInfo(
    id = id,
    name = "Budi Santoso",
    nickname = null,
    email = "budi@sman1samarinda.sch.id",
    image = null,
    emailVerified = true,
    active = true,
    secondaryEmail = null,
    createdAt = null,
    updatedAt = null,
)

fun currentUser(id: String = USER_ID) =
    CurrentUser(user = userInfo(id), profile = UserProfile.General, type = UserType.STUDENT)

/** Identity is half of "may I manage this club", so which user answers decides the whole screen. */
class FakeUserRepository : UserRepository {

    var answer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }
    val calls = mutableListOf<Boolean>()

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        calls += forceRefresh
        return answer()
    }

    override suspend fun getSessionAccess(): Resource<SessionAccess> =
        throw UnsupportedOperationException("the club screens never re-read the permission list")

    override suspend fun getUserType(): UserType = UserType.STUDENT

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> =
        throw UnsupportedOperationException("the club screens never write a profile")

    override suspend fun uploadImage(imageBytes: ByteArray, filename: String): Resource<UploadImage> =
        throw UnsupportedOperationException("the club screens upload through the presigned route")

    override fun clearCache() = Unit
}

class FakeUploadRepository : UploadRepository {

    var answer: (CreatePresigned) -> Resource<Presigned> = {
        Resource.Success(
            Presigned(
                uploadUrl = "https://s3.test/upload",
                previewUrl = "https://api.test/api/files/temp/EXTRACURRICULAR/banner.webp",
                key = "temp/EXTRACURRICULAR/banner.webp",
            )
        )
    }

    val requests = mutableListOf<CreatePresigned>()

    override suspend fun createPresignedUrl(reqPresigned: CreatePresigned): Resource<Presigned> {
        requests += reqPresigned
        return answer(reqPresigned)
    }
}

/**
 * Stands in for the real preferences file. DataStore writes by renaming a `.tmp` over the target,
 * which Windows refuses while the previous file is still open — so a file-backed store fails on the
 * second write for reasons that have nothing to do with what is under test.
 */
class InMemoryPreferences : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        mutex.withLock { transform(state.value).also { state.value = it } }
}
