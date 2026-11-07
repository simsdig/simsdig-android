package com.android.feature.directory

import com.android.core.common.Resource
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.domain.model.DirectoryAccount
import com.android.feature.directory.domain.model.DirectoryClass
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.domain.model.Gender
import com.android.feature.directory.domain.repository.DirectoryRepository
import com.android.feature.directory.ui.list.DirectoryListScroll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

fun directoryPerson(
    id: String,
    userId: String = "user-$id",
    name: String = "Orang $id",
    gender: Gender? = Gender.MALE,
    employmentStatus: String? = null,
) = DirectoryPerson(
    id = id,
    userId = userId,
    name = name,
    imageUrl = null,
    email = null,
    gender = gender,
    classId = null,
    className = null,
    nisn = null,
    nipd = null,
    nik = null,
    nip = null,
    birthPlace = null,
    birthDate = null,
    employmentStatus = employmentStatus,
)

fun directoryPage(
    people: List<DirectoryPerson>,
    page: Int = 1,
    limit: Int = 25,
    total: Int = people.size,
) = DirectoryPage(people = people, page = page, limit = limit, total = total)

internal fun directoryScroll(
    lastVisibleIndex: Int?,
    loadedCount: Int = 25,
    hasMore: Boolean = true,
    loading: Boolean = false,
) = DirectoryListScroll(
    lastVisibleIndex = lastVisibleIndex,
    loadedCount = loadedCount,
    hasMore = hasMore,
    loading = loading,
)

fun directoryAccount(
    id: String = "user-1",
    name: String = "Budi",
    email: String? = "budi@sekolah.id",
    secondaryEmail: String? = null,
    emailVerified: Boolean? = false,
) = DirectoryAccount(
    id = id,
    name = name,
    nickname = null,
    email = email,
    secondaryEmail = secondaryEmail,
    image = null,
    emailVerified = emailVerified,
    active = true,
    mustChangePassword = null,
    createdAt = null,
    updatedAt = null,
)

fun studentProfile(
    id: String = "student-1",
    userId: String = "user-1",
    hobby: String? = "Membaca",
    phone: String? = "628123456789",
    nationality: String? = "ID",
    address: UserAddress? = null,
    guardianName: String? = null,
) = UserProfile.Student(
    id = id,
    userId = userId,
    classId = "class-1",
    nisn = "0051234567",
    nipd = "1234",
    nik = null,
    birthPlace = "Samarinda",
    birthDate = null,
    gender = "MALE",
    bloodType = null,
    religion = "ISLAM",
    phone = phone,
    landline = null,
    address = address,
    familyCardNumber = null,
    birthCertificateNumber = null,
    specialNeeds = null,
    transportationMode = null,
    residenceType = null,
    distance = null,
    travelTime = null,
    weight = null,
    height = 170,
    headCircumference = null,
    siblings = null,
    numberOfSiblings = null,
    stepSiblings = null,
    adoptedSiblings = null,
    birthOrder = null,
    hobby = hobby,
    dream = null,
    nationality = nationality,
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
    guardian = guardianName?.let {
        com.android.core.common.user.model.GuardianInfo(
            name = it,
            nik = null,
            birthPlace = null,
            birthDate = null,
            education = null,
            occupation = null,
            income = null,
            phone = null,
            specialNeeds = null,
        )
    },
)

fun teacherProfile(
    id: String = "teacher-1",
    userId: String = "user-2",
    nip: String? = "198503022010012001",
    employmentStatus: String? = "PNS",
    address: UserAddress? = null,
) = UserProfile.Teacher(
    id = id,
    userId = userId,
    nuptk = null,
    nik = null,
    nip = nip,
    taxNumber = null,
    npwp = null,
    gender = "FEMALE",
    birthPlace = "Balikpapan",
    birthDate = null,
    bloodType = null,
    religion = "ISLAM",
    phone = "628123456789",
    landline = null,
    address = address,
    familyCardNumber = null,
    ptkType = null,
    ptkPosition = null,
    ptkStatus = null,
    assignmentDate = null,
    taxName = null,
    employmentStatus = employmentStatus,
    maritalStatus = null,
    spouseName = null,
    spouseNip = null,
    spouseOccupation = null,
    nationality = "ID",
    specialNeeds = null,
    father = null,
    mother = null,
)

fun teacherDetail(
    profileId: String = "teacher-1",
    account: DirectoryAccount = directoryAccount(id = "user-2", name = "Ibu Sari", email = "sari@sekolah.id"),
    profile: UserProfile = teacherProfile(),
) = DirectoryUserDetail(
    kind = DirectoryKind.TEACHER,
    profileId = profileId,
    account = account,
    type = DirectoryKind.TEACHER,
    profile = profile,
    schoolClass = null,
    roles = emptyList(),
    rolesAvailable = false,
)

fun studentDetail(
    profileId: String = "student-1",
    account: DirectoryAccount = directoryAccount(),
    profile: UserProfile = studentProfile(),
    type: DirectoryKind? = DirectoryKind.STUDENT,
) = DirectoryUserDetail(
    kind = DirectoryKind.STUDENT,
    profileId = profileId,
    account = account,
    type = type,
    profile = profile,
    schoolClass = DirectoryClass(id = "class-1", name = "X IPA 1", grade = 10, academicYear = "2026/2027"),
    roles = emptyList(),
    rolesAvailable = false,
)

class FakeDirectoryRepository : DirectoryRepository {

    data class PeopleCall(
        val kind: DirectoryKind,
        val page: Int,
        val limit: Int,
        val search: String?,
        val gender: String?,
        val employmentStatus: String?,
    )

    data class DetailCall(
        val kind: DirectoryKind,
        val profileId: String,
        val userId: String,
        val withAccount: Boolean,
    )

    data class UpdateCall(val userId: String, val body: CurrentUserRequest)

    val peopleCalls = mutableListOf<PeopleCall>()
    val detailCalls = mutableListOf<DetailCall>()
    val updateCalls = mutableListOf<UpdateCall>()

    /** Answers `getPeople`, keyed by the requested page. */
    var peopleAnswer: suspend (Int) -> Resource<DirectoryPage> = { page ->
        Resource.Success(directoryPage(emptyList(), page = page))
    }
    var detailAnswer: () -> Resource<DirectoryUserDetail> = { Resource.Success(studentDetail()) }
    var updateAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    override fun getPeople(
        kind: DirectoryKind,
        page: Int,
        limit: Int,
        search: String?,
        gender: String?,
        employmentStatus: String?,
    ): Flow<Resource<DirectoryPage>> = flow {
        peopleCalls += PeopleCall(kind, page, limit, search, gender, employmentStatus)
        emit(Resource.Loading())
        emit(peopleAnswer(page))
    }

    override fun getPersonDetail(
        kind: DirectoryKind,
        profileId: String,
        userId: String,
        withAccount: Boolean,
    ): Flow<Resource<DirectoryUserDetail>> = flow {
        detailCalls += DetailCall(kind, profileId, userId, withAccount)
        emit(Resource.Loading())
        emit(detailAnswer())
    }

    override fun updatePerson(userId: String, body: CurrentUserRequest): Flow<Resource<Unit>> = flow {
        updateCalls += UpdateCall(userId, body)
        emit(Resource.Loading())
        emit(updateAnswer())
    }
}
