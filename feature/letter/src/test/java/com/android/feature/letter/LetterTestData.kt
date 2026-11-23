package com.android.feature.letter

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.core.common.user.model.UserInfo as CoreUserInfo
import com.android.feature.letter.data.remote.dto.Actor
import com.android.feature.letter.data.remote.dto.ActorDetail
import com.android.feature.letter.data.remote.dto.Applicant
import com.android.feature.letter.data.remote.dto.HistoryDetailItem
import com.android.feature.letter.data.remote.dto.HistoryItem
import com.android.feature.letter.data.remote.dto.LetterAttachmentDto
import com.android.feature.letter.data.remote.dto.RecipientsDetailItem
import com.android.feature.letter.data.remote.dto.RecipientsItem
import com.android.feature.letter.data.remote.dto.ResultDetail
import com.android.feature.letter.data.remote.dto.ResultLetter
import com.android.feature.letter.data.remote.dto.ResultListRecipients
import com.android.feature.letter.data.remote.dto.Reviewer
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.UserInfo
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.domain.repository.LetterRepository
import io.mockk.every
import io.mockk.mockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.util.TimeZone

/** UTC+8, the zone this app is actually read in. Pinned so a date assertion says the same thing
 *  on the CI node as it does on a Samarinda laptop. */
val WITA: TimeZone = TimeZone.getTimeZone("Asia/Makassar")

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * `LetterCreateViewModel`'s channel is `Channel.BUFFERED`, but revise, list and detail all use the
 * default **rendezvous** `Channel()` with `trySend` — which drops the effect on the floor unless a
 * receiver is already suspended on it. So the collector has to be running *before* the intent is
 * called, and it has to be unconfined, or the emission and the assertion never meet. Follows
 * `JadwalTestData.record`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * `android.util.Log` is a throwing stub on the JVM unit-test classpath and this repo sets no
 * `testOptions.unitTests.isReturnDefaultValues` anywhere, so a ViewModel that merely logs a
 * diagnostic fails the test at the diagnostic rather than at the assertion.
 * `LetterCreateViewModel` reaches `Log.d` and `Log.e`; list and revise reach `Log.e`.
 */
fun silenceAndroidLog() {
    mockkStatic(Log::class)
    every { Log.d(any(), any<String>()) } returns 0
    every { Log.i(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>()) } returns 0
    every { Log.e(any(), any<String>()) } returns 0
}

/**
 * A 2xx whose payload is missing — `Resource.Success` with a null `data`.
 *
 * `Resource.Success<T>` takes a non-null `T`, so this shape cannot be written directly for a
 * `Resource<LetterDetail>`; the erased cast is the only way to hand a ViewModel the case its
 * `result.data != null` check actually guards against.
 */
@Suppress("UNCHECKED_CAST")
fun <T : Any> successWithNoData(): Resource<T> = Resource.Success<T?>(null) as Resource<T>

// ---- DTO fixtures ----

fun attachmentDto(
    type: String? = "DOCUMENT",
    key: String? = "letters/staged/2026/surat-izin.pdf",
) = LetterAttachmentDto(type = type, key = key)

fun actor(id: String? = "user-9", name: String? = "Sri Wahyuni") =
    Actor(id = id, name = name, email = "sri@sekolah.id", image = null)

fun actorDetail(id: String? = "user-9", name: String? = "Sri Wahyuni") =
    ActorDetail(id = id, name = name, email = "sri@sekolah.id", image = null)

fun historyItem(
    status: String? = "PENDING",
    timestamp: String? = "2026-08-27T08:30:00.000Z",
    note: String? = "Diajukan",
    attachment: String? = null,
    attachments: List<LetterAttachmentDto?>? = listOf(attachmentDto()),
) = HistoryItem(
    actor = actor(),
    note = note,
    attachment = attachment,
    attachments = attachments,
    status = status,
    timestamp = timestamp,
)

fun historyDetailItem(
    status: String? = "PENDING",
    timestamp: String? = "2026-08-27T08:30:00.000Z",
    note: String? = "Diajukan",
    attachment: String? = null,
    attachments: List<LetterAttachmentDto?>? = listOf(attachmentDto()),
) = HistoryDetailItem(
    actor = actorDetail(),
    note = note,
    attachment = attachment,
    attachments = attachments,
    status = status,
    timestamp = timestamp,
)

/** The list/create/update payload. Every optional field is filled so a mapper test that drops one
 *  fails loudly; individual tests null out only what they are about. */
fun resultLetter(
    id: String? = "letter-1",
    status: String? = "PENDING",
    letterType: String? = "DISPENSATION",
    createdAt: String? = "2026-08-27T08:30:00.000Z",
    attachments: List<LetterAttachmentDto?>? = listOf(attachmentDto()),
    history: List<HistoryItem?>? = listOf(historyItem()),
    recipients: List<RecipientsItem?>? = listOf(
        RecipientsItem(id = "user-2", name = "Budi Santoso", email = "budi@sekolah.id", image = null)
    ),
) = ResultLetter(
    reason = "Mengikuti lomba olimpiade sains tingkat provinsi",
    letterDate = "2026-08-28",
    subject = "Permohonan Dispensasi",
    letterResult = "letters/result/surat-dispensasi.pdf",
    reviewer = Reviewer(id = "user-9", name = "Sri Wahyuni", email = "sri@sekolah.id", image = null),
    history = history,
    applicant = Applicant(id = "user-1", name = "Fauzan", email = "fauzan@sekolah.id", image = null),
    createdAt = createdAt,
    attachments = attachments,
    recipients = recipients,
    id = id,
    letterType = letterType,
    status = status,
    letterNumber = "421/SMA-1/VIII/2026",
    updatedAt = "2026-08-27T09:00:00.000Z",
    beginDate = "2026-08-28T07:00:00.000Z",
    endDate = "2026-08-29T15:30:00.000Z",
    isPrinted = true,
)

/** The detail payload. A separate DTO tree from [resultLetter] carrying the same fields — the
 *  mapper has two near-identical branches and they are free to drift apart. */
fun resultDetail(
    id: String? = "letter-1",
    status: String? = "PENDING",
    letterType: String? = "DISPENSATION",
    attachments: List<LetterAttachmentDto?>? = listOf(attachmentDto()),
    history: List<HistoryDetailItem?>? = listOf(historyDetailItem()),
) = ResultDetail(
    reason = "Mengikuti lomba olimpiade sains tingkat provinsi",
    letterDate = "2026-08-28",
    subject = "Permohonan Dispensasi",
    letterResult = "letters/result/surat-dispensasi.pdf",
    reviewer = Reviewer(id = "user-9", name = "Sri Wahyuni", email = "sri@sekolah.id", image = null),
    history = history,
    applicant = Applicant(id = "user-1", name = "Fauzan", email = "fauzan@sekolah.id", image = null),
    createdAt = "2026-08-27T08:30:00.000Z",
    attachments = attachments,
    recipients = listOf(
        RecipientsDetailItem(id = "user-2", name = "Budi Santoso", email = "budi@sekolah.id", image = null)
    ),
    id = id,
    letterType = letterType,
    status = status,
    letterNumber = "421/SMA-1/VIII/2026",
    updatedAt = "2026-08-27T09:00:00.000Z",
    beginDate = "2026-08-28T07:00:00.000Z",
    endDate = "2026-08-29T15:30:00.000Z",
    isPrinted = true,
)

fun resultListRecipients(id: String? = "user-2", name: String? = "Budi Santoso") =
    ResultListRecipients(id = id, name = name, email = "budi@sekolah.id", image = null)

// ---- domain fixtures ----

fun letterAttachment(
    type: String = "DOCUMENT",
    key: String = "letters/staged/2026/surat-izin.pdf",
) = LetterAttachment(type = type, key = key)

fun letter(
    id: String? = "letter-1",
    subject: String? = "Permohonan Dispensasi",
    reason: String? = "Mengikuti lomba olimpiade sains tingkat provinsi",
    letterType: String? = "DISPENSATION",
    status: String? = "PENDING",
    createdAt: String? = "2026-08-27T08:30:00.000Z",
    reviewer: String? = "Sri Wahyuni",
) = Letter(
    id = id,
    subject = subject,
    reason = reason,
    letterType = letterType,
    beginDate = "2026-08-28T07:00:00.000Z",
    endDate = "2026-08-29T15:30:00.000Z",
    recipientIds = listOf("user-2"),
    attachments = listOf(letterAttachment()),
    isPrinted = true,
    createdAt = createdAt,
    updatedAt = "2026-08-27T09:00:00.000Z",
    status = status,
    reviewer = reviewer,
)

fun history(
    status: String? = "PENDING",
    timestamp: String? = "2026-08-27T08:30:00.000Z",
    note: String? = "Diajukan",
) = History(
    actor = UserInfo(id = "user-9", name = "Sri Wahyuni", email = "sri@sekolah.id", image = null),
    note = note,
    attachment = null,
    attachments = listOf(letterAttachment()),
    status = status,
    timestamp = timestamp,
)

fun letterDetail(
    id: String? = "letter-1",
    subject: String? = "Permohonan Dispensasi",
    letterType: String? = "DISPENSATION",
    status: String? = "PENDING",
    beginDate: String? = "2026-08-28T07:00:00.000Z",
    endDate: String? = "2026-08-29T15:30:00.000Z",
    attachments: List<LetterAttachment>? = listOf(letterAttachment()),
    recipients: List<UserInfo>? = listOf(UserInfo(id = "user-2", name = "Budi Santoso")),
    history: List<History>? = listOf(history()),
    isPrinted: Boolean? = true,
) = LetterDetail(
    id = id,
    subject = subject,
    reason = "Mengikuti lomba olimpiade sains tingkat provinsi",
    letterType = letterType,
    beginDate = beginDate,
    endDate = endDate,
    letterDate = "2026-08-28",
    letterNumber = "421/SMA-1/VIII/2026",
    letterResult = "letters/result/surat-dispensasi.pdf",
    attachments = attachments,
    isPrinted = isPrinted,
    status = status,
    createdAt = "2026-08-27T08:30:00.000Z",
    updatedAt = "2026-08-27T09:00:00.000Z",
    applicant = UserInfo(id = "user-1", name = "Fauzan"),
    reviewer = UserInfo(id = "user-9", name = "Sri Wahyuni"),
    recipients = recipients,
    history = history,
)

fun listRecipients(id: String? = "user-2", name: String? = "Budi Santoso") =
    ListRecipients(id = id, name = name, email = "budi@sekolah.id", image = null)

/** A picked name as the picker hands it back: id and label together. */
fun picked(id: String, name: String = "Budi Santoso") = DropdownOption(id, name)

/**
 * Records every read and answers from a settable lambda, following `FakeJadwalRepository`.
 *
 * What reached the repository is half of what these tests assert: `forceRefresh` is the only
 * difference between pull-to-refresh and a screen redrawing off the 2-minute cache, and the
 * `LetterActions` body is where RESUBMIT's deliberately-smaller contract shows up.
 */
class FakeLetterRepository : LetterRepository {

    /** One entry per read, holding the `forceRefresh` it was asked with. */
    val userLetterCalls = mutableListOf<Boolean>()
    val detailCalls = mutableListOf<String>()
    val created = mutableListOf<CreateLetter>()
    val updated = mutableListOf<Pair<String, LetterActions>>()
    val deleted = mutableListOf<String>()
    /** Every candidate read, as (search, letterType), in order. */
    val recipientQueries = mutableListOf<Pair<String?, LetterType?>>()

    var lettersAnswer: () -> Resource<List<Letter>> = { Resource.Success(emptyList()) }
    var detailAnswer: () -> Resource<LetterDetail> = { Resource.Success(letterDetail()) }
    var recipientsAnswer: () -> Resource<List<ListRecipients>> = { Resource.Success(emptyList()) }
    var createAnswer: () -> Resource<Letter> = { Resource.Success(letter()) }
    var updateAnswer: () -> Resource<Letter> = { Resource.Success(letter()) }
    var deleteAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }
    val approvalCalls = mutableListOf<Int>()
    val decisions = mutableListOf<Pair<String, RequestDecision>>()
    var approvalsAnswer: () -> Resource<DispositionPage<Letter>> =
        { Resource.Success(DispositionPage(emptyList(), 1, 0, false)) }
    var decideAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    /**
     * When set, a detail read stops before answering until the deferred completes — the difference
     * between a request that is merely queued and one that is genuinely in flight.
     */
    var detailInFlight: CompletableDeferred<Unit>? = null

    override suspend fun createLetter(reqLetter: CreateLetter): Resource<Letter> {
        created += reqLetter
        return createAnswer()
    }

    override suspend fun getUserLetters(forceRefresh: Boolean): Resource<List<Letter>> {
        userLetterCalls += forceRefresh
        return lettersAnswer()
    }

    override suspend fun getListRecipients(
        search: String?,
        letterType: LetterType?
    ): Resource<List<ListRecipients>> {
        recipientQueries += search to letterType
        return recipientsAnswer()
    }

    override suspend fun getLetterDetail(letterId: String): Resource<LetterDetail> {
        detailCalls += letterId
        detailInFlight?.await()
        return detailAnswer()
    }

    override suspend fun updateLetter(letterId: String, reqLetter: LetterActions): Resource<Letter> {
        updated += letterId to reqLetter
        return updateAnswer()
    }

    override suspend fun deleteLetter(letterId: String): Resource<Unit> {
        deleted += letterId
        return deleteAnswer()
    }

    override suspend fun getApprovals(page: Int): Resource<DispositionPage<Letter>> {
        approvalCalls += page
        return approvalsAnswer()
    }

    override suspend fun decideRequest(letterId: String, decision: RequestDecision): Resource<Unit> {
        decisions += letterId to decision
        return decideAnswer()
    }
}

/**
 * The signed-in reader, as the create form reads them off the session.
 *
 * Defaults to the same id and name `resultLetter`/`letterDetail` give their applicant, so a create
 * test and a revise test are talking about one person — the applicant is now a name inside the
 * letter (CR-741), and the two halves have to agree on which name that is.
 */
fun currentUser(id: String = "user-1", name: String = "Fauzan") = CurrentUser(
    user = CoreUserInfo(
        id = id,
        name = name,
        nickname = null,
        email = "fauzan@sekolah.id",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null,
    ),
    profile = UserProfile.General,
    type = UserType.STUDENT,
)

/** Answers the one read the letter forms make of it; the rest of the interface is inert here. */
class FakeUserRepository : UserRepository {

    var answer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> = answer()

    override suspend fun getSessionAccess(): Resource<SessionAccess> =
        throw UnsupportedOperationException("only the inbox re-reads the permission list, through a mock")

    override suspend fun getUserType(): UserType = UserType.STUDENT

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> =
        throw UnsupportedOperationException("the letter screens never write a profile")

    override suspend fun uploadImage(imageBytes: ByteArray, filename: String): Resource<UploadImage> =
        throw UnsupportedOperationException("the letter screens upload through the presigned route")

    override fun clearCache() = Unit
}
