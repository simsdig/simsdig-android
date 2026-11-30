package com.android.feature.achievement

import com.android.core.common.Resource
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

const val SELF_ID = "user-self"

/**
 * Hand-written, following the `FakeJadwalRepository` precedent: what reached the repository is half
 * of what these tests assert, so the recorded calls matter as much as the answers.
 *
 * The other collaborators are mocked instead — `SessionRepository` and `UserRepository` carry two
 * dozen members between them and the form touches two.
 */
class FakeAchievementRepository : AchievementRepository {

    var detail: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))
    var createResult: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))
    var updateResult: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))

    /** What `/me` answers with. Empty by default, which is what the create form expects. */
    var listResult: Resource<List<Achievement>> = Resource.Success(emptyList())

    /** What the school-wide list answers with. */
    var allResult: Resource<List<Achievement>> = Resource.Success(emptyList())

    var verifyResult: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1", status = "APPROVED"))
    var deleteResult: Resource<Unit> = Resource.Success(Unit)

    /** What the team-member picker is offered. Empty by default. */
    var candidatesResult: Resource<List<TeamMemberCandidate>> = Resource.Success(emptyList())

    /**
     * Held open, a `/me` read parks here instead of answering.
     *
     * That is the only way to look at the screen while the request is still in flight, and the list
     * screen keeps two states apart that exist only then — `isLoading` for the first load and
     * `isRefreshing` for a pull-to-refresh over rows already on screen.
     */
    var listGate: CompletableDeferred<Unit>? = null

    /** The same trick for the detail read, which the edit form waits on as `isLoadingRecord`. */
    var detailGate: CompletableDeferred<Unit>? = null

    /** And for the two writes, which the form waits on as `isSubmitting`. */
    var writeGate: CompletableDeferred<Unit>? = null

    /** Per-status answers for the school-wide list; [allResult] covers any status not named. */
    val allByStatus = mutableMapOf<String?, Resource<List<Achievement>>>()

    /** Held open per status, a school-wide read parks here, which is how a slow answer is staged. */
    val allGates = mutableMapOf<String?, CompletableDeferred<Unit>>()

    /** Held open, a verification or deletion parks here: the screen is "acting" only then. */
    var actionGate: CompletableDeferred<Unit>? = null

    /** The status each school-wide read carried, null for "all". */
    val allCalls = mutableListOf<String?>()

    /** One entry per verification: the id, whether it approved, and the note. */
    val verified = mutableListOf<Triple<String, Boolean, String?>>()
    val deleted = mutableListOf<String>()

    val created = mutableListOf<CreateAchievement>()
    val updated = mutableListOf<UpdateAchievement>()

    /** One entry per `/me` read, each recording the `forceRefresh` it was asked with. */
    val listCalls = mutableListOf<Boolean>()

    /** The ids the detail route was asked for, in order. */
    val detailCalls = mutableListOf<String>()

    /** The `search` each candidates read carried, null included. */
    val candidateSearches = mutableListOf<String?>()

    override suspend fun getMyAchievements(forceRefresh: Boolean): Resource<List<Achievement>> {
        listCalls += forceRefresh
        listGate?.await()
        return listResult
    }

    override suspend fun getAchievements(status: String?): Resource<List<Achievement>> {
        allCalls += status
        allGates[status]?.await()
        return allByStatus[status] ?: allResult
    }

    override suspend fun verifyAchievement(
        achievementId: String,
        approve: Boolean,
        note: String?
    ): Resource<Achievement> {
        verified += Triple(achievementId, approve, note)
        actionGate?.await()
        return verifyResult
    }

    override suspend fun deleteAchievement(achievementId: String): Resource<Unit> {
        deleted += achievementId
        actionGate?.await()
        return deleteResult
    }

    override suspend fun getAchievement(achievementId: String): Resource<Achievement> {
        detailCalls += achievementId
        detailGate?.await()
        return detail
    }

    override suspend fun createAchievement(req: CreateAchievement): Resource<Achievement> {
        created += req
        writeGate?.await()
        return createResult
    }

    override suspend fun updateAchievement(req: UpdateAchievement): Resource<Achievement> {
        updated += req
        writeGate?.await()
        return updateResult
    }

    override suspend fun getTeamMemberCandidates(search: String?): Resource<List<TeamMemberCandidate>> {
        candidateSearches += search
        return candidatesResult
    }
}

fun currentUser(userId: String = SELF_ID) = CurrentUser(
    user = UserInfo(
        id = userId,
        name = "Fauzan",
        nickname = null,
        email = "fauzan@example.test",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null
    ),
    profile = UserProfile.General,
    type = UserType.STUDENT
)

/**
 * One stored achievement, filled in the way the server actually answers — every field populated, so
 * a test that cares about one of them says so by overriding exactly that one.
 */
fun achievement(
    id: String? = "ach-1",
    name: String? = "Juara 1 OSN",
    participantType: String? = "INDIVIDUAL",
    members: List<AchievementMember> = listOf(AchievementMember(id = SELF_ID, name = "Fauzan")),
    type: String? = "SAINS",
    level: String? = "PROVINSI",
    date: String? = "2026-05-10T00:00:00.000Z",
    organizer: String? = "Dinas Pendidikan Provinsi",
    rank: Int? = 1,
    photoUrl: String? = "https://cdn.test/foto.jpg",
    photoKey: String? = "uploads/foto.jpg",
    attachmentUrl: String? = "https://cdn.test/sertifikat.pdf",
    attachmentKey: String? = "uploads/sertifikat.pdf",
    submittedById: String? = SELF_ID,
    status: String? = "PENDING",
    rejectionNote: String? = null
) = Achievement(
    id = id,
    name = name,
    participantType = participantType,
    members = members,
    type = type,
    level = level,
    date = date,
    organizer = organizer,
    rank = rank,
    photoUrl = photoUrl,
    photoKey = photoKey,
    attachmentUrl = attachmentUrl,
    attachmentKey = attachmentKey,
    submittedById = submittedById,
    status = status,
    rejectionNote = rejectionNote
)

/**
 * Attaches a collector to a ViewModel's effect channel and hands back the list it fills. Unconfined,
 * so each effect lands in the list the moment it is sent and their order is the order asserted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.recordEffects(source: Flow<T>): List<T> {
    val effects = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        source.collect { effects += it }
    }
    return effects
}

/** A record someone else owns, opened by a verifier who is not a member of it. */
fun foreignIndividual() = achievement(
    participantType = "INDIVIDUAL",
    members = listOf(AchievementMember(id = "owner", name = "Aulia")),
    submittedById = "owner"
)

fun foreignTeam() = achievement(
    participantType = "GROUP",
    members = listOf(
        AchievementMember(id = "owner", name = "Aulia"),
        AchievementMember(id = "mate", name = "Bima")
    ),
    submittedById = "owner"
)

/** The submitter is not the first member, which is where "first member" and "owner" part ways. */
fun foreignTeamSubmittedBySecond() = achievement(
    participantType = "GROUP",
    members = listOf(
        AchievementMember(id = "owner", name = "Aulia"),
        AchievementMember(id = "mate", name = "Bima")
    ),
    submittedById = "mate"
)
