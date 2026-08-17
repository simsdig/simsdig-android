package com.android.feature.profile

import com.android.core.common.Resource
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.AuthRepository
import com.android.core.common.session.ChangePasswordRepository
import com.android.core.common.session.model.SessionResp
import com.android.core.common.user.UserRepository
import com.android.core.common.user.location.LocationRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * The channel is a rendezvous one, so `trySend` drops the effect unless a receiver is already
 * suspended on it — the collector has to be running *before* the intent is called, and it has to
 * be unconfined, or the emission and the assertion never meet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

fun userInfo(
    id: String = "user-1",
    name: String = "Budi Santoso",
    nickname: String? = "Budi",
    email: String = "budi@sman1samarinda.sch.id",
    image: String? = null,
    secondaryEmail: String? = null,
) = UserInfo(
    id = id,
    name = name,
    nickname = nickname,
    email = email,
    image = image,
    emailVerified = true,
    active = true,
    secondaryEmail = secondaryEmail,
    createdAt = null,
    updatedAt = null,
)

fun studentProfile(
    id: String = "student-1",
    userId: String = "user-1",
    nisn: String? = "0051234567",
    phone: String? = "628123456789",
    birthDate: String? = "2008-05-17",
    hobby: String? = "Membaca",
    nationality: String? = "ID",
    address: UserAddress? = null,
    guardianName: String? = null,
    father: ParentInfo? = null,
) = UserProfile.Student(
    id = id,
    userId = userId,
    classId = "class-1",
    nisn = nisn,
    nipd = "1234",
    nik = null,
    birthPlace = "Samarinda",
    birthDate = birthDate,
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
    father = father,
    mother = null,
    guardian = guardianName?.let {
        GuardianInfo(
            name = it,
            nik = null,
            birthPlace = null,
            birthDate = null,
            education = null,
            occupation = null,
            income = null,
            phone = "081200001111",
            specialNeeds = null,
        )
    },
)

fun teacherProfile(
    nip: String? = "198503022010012001",
    nuptk: String? = null,
    address: UserAddress? = null,
) = UserProfile.Teacher(
    id = "teacher-1",
    userId = "user-2",
    nuptk = nuptk,
    nik = null,
    nip = nip,
    taxNumber = null,
    npwp = null,
    gender = "FEMALE",
    birthPlace = "Balikpapan",
    birthDate = null,
    bloodType = null,
    religion = "ISLAM",
    phone = "628111222333",
    landline = null,
    address = address,
    familyCardNumber = null,
    ptkType = null,
    ptkPosition = null,
    ptkStatus = null,
    assignmentDate = null,
    taxName = null,
    employmentStatus = "PNS",
    maritalStatus = null,
    spouseName = null,
    spouseNip = null,
    spouseOccupation = null,
    nationality = "ID",
    specialNeeds = null,
    father = null,
    mother = null,
)

fun staffProfile(
    nip: String? = "198701012011011002",
    address: UserAddress? = null,
) = UserProfile.Staff(
    id = "staff-1",
    userId = "user-3",
    nuptk = null,
    nik = null,
    nip = nip,
    taxNumber = null,
    npwp = null,
    gender = "MALE",
    birthPlace = "Tenggarong",
    birthDate = null,
    bloodType = null,
    religion = "ISLAM",
    phone = "628999888777",
    landline = null,
    address = address,
    familyCardNumber = null,
    ptkType = null,
    ptkPosition = null,
    ptkStatus = null,
    assignmentDate = null,
    taxName = null,
    employmentStatus = "PPPK",
    maritalStatus = null,
    spouseName = null,
    spouseNip = null,
    spouseOccupation = null,
    nationality = "ID",
    specialNeeds = null,
    father = null,
    mother = null,
)

fun currentUser(
    user: UserInfo = userInfo(),
    profile: UserProfile = studentProfile(),
    type: UserType = UserType.STUDENT,
) = CurrentUser(user = user, profile = profile, type = type)

/** A `GENERAL` account: no role profile, and the one type whose address is never validated. */
fun generalUser() = CurrentUser(
    user = userInfo(id = "user-9", name = "Wali Murid", nickname = null),
    profile = UserProfile.General,
    type = UserType.GENERAL,
)

val kaltim = LocationItem("64", "Kalimantan Timur")
val samarinda = LocationItem("6472", "Samarinda")
val samarindaUlu = LocationItem("647201", "Samarinda Ulu")
val airPutih = LocationItem("6472011001", "Air Putih")
val indonesia = LocationItem("ID", "Indonesia")
val malaysia = LocationItem("MY", "Malaysia")

class FakeUserRepository : UserRepository {

    var currentUserAnswer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }
    var updateAnswer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }
    var uploadAnswer: () -> Resource<UploadImage> = { Resource.Success(UploadImage("uploads/photo.jpg")) }

    /** One entry per read, holding the `forceRefresh` it was asked with. */
    val currentUserCalls = mutableListOf<Boolean>()
    val updateCalls = mutableListOf<UpdateCurrentUserRequest>()
    var cacheCleared = 0
        private set

    override suspend fun getCurrentUser(forceRefresh: Boolean): Resource<CurrentUser> {
        currentUserCalls += forceRefresh
        return currentUserAnswer()
    }

    override suspend fun getUserType(): UserType = UserType.STUDENT

    override suspend fun updateCurrentUser(request: UpdateCurrentUserRequest): Resource<CurrentUser> {
        updateCalls += request
        return updateAnswer()
    }

    override suspend fun uploadImage(imageBytes: ByteArray, filename: String): Resource<UploadImage> =
        uploadAnswer()

    override fun clearCache() {
        cacheCleared++
    }
}

class FakeLocationRepository : LocationRepository {

    var provinces: Resource<List<LocationItem>> = Resource.Success(listOf(kaltim))
    var regencies: Resource<List<LocationItem>> = Resource.Success(listOf(samarinda))
    var districts: Resource<List<LocationItem>> = Resource.Success(listOf(samarindaUlu))
    var villages: Resource<List<LocationItem>> = Resource.Success(listOf(airPutih))
    var countries: Resource<List<LocationItem>> = Resource.Success(listOf(indonesia, malaysia))

    val regencyRequests = mutableListOf<String>()
    val districtRequests = mutableListOf<String>()
    val villageRequests = mutableListOf<String>()
    var countryRequests = 0
        private set

    override suspend fun getProvinces() = provinces

    override suspend fun getRegencies(provinceCode: String) =
        regencies.also { regencyRequests += provinceCode }

    override suspend fun getDistricts(regencyCode: String) =
        districts.also { districtRequests += regencyCode }

    override suspend fun getVillages(districtCode: String) =
        villages.also { villageRequests += districtCode }

    override suspend fun getCountries() = countries.also { countryRequests++ }
}

class FakeChangePasswordRepository : ChangePasswordRepository {

    var answer: () -> Resource<String?> = { Resource.Success("rotated-token") }

    data class Call(val currentPassword: String, val newPassword: String, val revokeOtherSessions: Boolean)

    val calls = mutableListOf<Call>()

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        revokeOtherSessions: Boolean
    ): Resource<String?> {
        calls += Call(currentPassword, newPassword, revokeOtherSessions)
        return answer()
    }
}

class FakeAuthRepository : AuthRepository {

    var signOutCalls = 0
        private set

    override suspend fun getSession(): Resource<SessionResp> =
        throw UnsupportedOperationException("the profile tab never reads the session")

    override suspend fun signOut(success: Boolean): Resource<Boolean> {
        signOutCalls++
        return Resource.Success(true)
    }
}

class FakePushTokenLifecycle : PushTokenLifecycle {

    var signedOutCalls = 0
        private set

    override suspend fun onSignedIn() = Unit

    override suspend fun onSignedOut() {
        signedOutCalls++
    }
}
