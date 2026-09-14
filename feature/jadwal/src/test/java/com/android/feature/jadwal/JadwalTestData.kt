package com.android.feature.jadwal

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.repository.JadwalRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * The channel is a rendezvous one, so `trySend` drops the effect unless a receiver is already
 * suspended on it — the collector has to be running *before* the intent is called, and it has to be
 * unconfined, or the emission and the assertion never meet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * One timetable slot. [dayOfWeek] is the backend's own integer — 0 is Minggu, 6 is Sabtu — and is
 * left as an explicit parameter everywhere it matters, because that convention is the one thing in
 * this feature nobody can guess right.
 */
fun scheduleEntry(
    id: String = "schedule-1",
    dayOfWeek: Int = 1,
    classId: String = "class-1",
    className: String = "XII IPA 1",
    grade: Int? = 12,
    subjectName: String = "Matematika",
    subjectCode: String? = "MTK",
    teacherName: String? = "Sri Wahyuni",
    timeSlotName: String = "Jam ke-1",
    startTime: String = "07:00",
    endTime: String = "07:45",
    order: Int = 1,
    academicPeriodName: String? = "Ganjil 2026/2027",
) = ScheduleEntry(
    id = id,
    dayOfWeek = dayOfWeek,
    classId = classId,
    className = className,
    grade = grade,
    subjectName = subjectName,
    subjectCode = subjectCode,
    teacherName = teacherName,
    timeSlotName = timeSlotName,
    startTime = startTime,
    endTime = endTime,
    order = order,
    academicPeriodName = academicPeriodName,
)

fun userInfo(
    id: String = "user-1",
    name: String = "Budi Santoso",
) = UserInfo(
    id = id,
    name = name,
    nickname = null,
    email = "budi@sman1samarinda.sch.id",
    image = null,
    emailVerified = true,
    active = true,
    secondaryEmail = null,
    createdAt = null,
    updatedAt = null,
)

/** [classId] null is a student not yet placed in a rombel — the case with no timetable at all. */
fun studentProfile(
    id: String = "student-1",
    classId: String? = "class-1",
) = UserProfile.Student(
    id = id,
    userId = "user-1",
    classId = classId,
    nisn = null,
    nipd = null,
    nik = null,
    birthPlace = null,
    birthDate = null,
    gender = null,
    bloodType = null,
    religion = null,
    phone = null,
    landline = null,
    address = null,
    familyCardNumber = null,
    birthCertificateNumber = null,
    specialNeeds = null,
    transportationMode = null,
    residenceType = null,
    distance = null,
    travelTime = null,
    weight = null,
    height = null,
    headCircumference = null,
    siblings = null,
    numberOfSiblings = null,
    stepSiblings = null,
    adoptedSiblings = null,
    birthOrder = null,
    hobby = null,
    dream = null,
    nationality = null,
    familyStatus = null,
    skhun = null,
    registrationType = null,
    entryDate = null,
    hasFormalPaud = null,
    hasNonFormalPaud = null,
    languageAtHome = null,
    elementarySchool = null,
    juniorHighSchool = null,
    seniorHighSchool = null,
    kpsPkh = null,
    kip = null,
    pip = null,
    father = null,
    mother = null,
    guardian = null,
)

fun teacherProfile(id: String = "teacher-1") = UserProfile.Teacher(
    id = id,
    userId = "user-2",
    nuptk = null,
    nik = null,
    nip = null,
    taxNumber = null,
    npwp = null,
    gender = null,
    birthPlace = null,
    birthDate = null,
    bloodType = null,
    religion = null,
    phone = null,
    landline = null,
    address = null,
    familyCardNumber = null,
    ptkType = null,
    ptkPosition = null,
    ptkStatus = null,
    assignmentDate = null,
    taxName = null,
    employmentStatus = null,
    maritalStatus = null,
    spouseName = null,
    spouseNip = null,
    spouseOccupation = null,
    nationality = null,
    specialNeeds = null,
    father = null,
    mother = null,
)

fun staffProfile(id: String = "staff-1") = UserProfile.Staff(
    id = id,
    userId = "user-3",
    nuptk = null,
    nik = null,
    nip = null,
    taxNumber = null,
    npwp = null,
    gender = null,
    birthPlace = null,
    birthDate = null,
    bloodType = null,
    religion = null,
    phone = null,
    landline = null,
    address = null,
    familyCardNumber = null,
    ptkType = null,
    ptkPosition = null,
    ptkStatus = null,
    assignmentDate = null,
    taxName = null,
    employmentStatus = null,
    maritalStatus = null,
    spouseName = null,
    spouseNip = null,
    spouseOccupation = null,
    nationality = null,
    specialNeeds = null,
    father = null,
    mother = null,
)

fun currentUser(
    profile: UserProfile = studentProfile(),
    type: UserType = UserType.STUDENT,
) = CurrentUser(user = userInfo(), profile = profile, type = type)

/**
 * Answers `getCurrentUser` from a settable lambda and records the `forceRefresh` of every read —
 * the timetable's scope comes from here, so which profile is served decides which rombel's lessons
 * the repository asks for.
 */
class FakeUserRepository : UserRepository {

    var currentUserAnswer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }

    /** One entry per read, holding the `forceRefresh` it was asked with. */
    val currentUserCalls = mutableListOf<Boolean>()

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        currentUserCalls += forceRefresh
        return currentUserAnswer()
    }

    override suspend fun getSessionAccess(): Resource<SessionAccess> =
        throw UnsupportedOperationException("the timetable never re-reads the permission list")

    override suspend fun getUserType(): UserType = UserType.STUDENT

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> =
        throw UnsupportedOperationException("the timetable never writes a profile")

    override suspend fun uploadImage(imageBytes: ByteArray, filename: String): Resource<UploadImage> =
        throw UnsupportedOperationException("the timetable never uploads anything")

    override fun clearCache() = Unit
}

/**
 * Records every read and answers from a settable lambda, so a ViewModel test states what came back
 * and then asserts what was asked for — `forceRefresh` above all, which is the only difference
 * between pull-to-refresh and a screen that redraws the same cached day.
 */
class FakeJadwalRepository : JadwalRepository {

    /** One entry per read, holding the `forceRefresh` it was asked with. */
    val calls = mutableListOf<Boolean>()

    var answer: () -> Resource<List<ScheduleEntry>> = { Resource.Success(emptyList()) }

    /**
     * When set, a read stops after [Resource.Loading] until the deferred is completed — the
     * difference between a request that is merely queued and one that is genuinely in flight.
     */
    var inFlight: CompletableDeferred<Unit>? = null

    override suspend fun getSchedules(forceRefresh: Boolean): Resource<List<ScheduleEntry>> {
        calls += forceRefresh
        inFlight?.await()
        return answer()
    }
}
