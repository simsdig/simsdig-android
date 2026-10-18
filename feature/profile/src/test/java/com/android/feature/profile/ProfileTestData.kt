package com.android.feature.profile

import com.android.core.common.Resource
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.ChangePasswordRepository
import com.android.core.common.user.UserRepository
import com.android.core.common.user.location.LocationRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UploadImage
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryEntry
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.model.SignInMethod
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.Instant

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

    override suspend fun getSessionAccess(): Resource<SessionAccess> =
        throw UnsupportedOperationException("the profile screens never re-read the permission list")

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

    var answer: () -> Resource<Unit> = { Resource.Success(Unit) }

    data class Call(val currentPassword: String, val newPassword: String)

    val calls = mutableListOf<Call>()

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit> {
        calls += Call(currentPassword, newPassword)
        return answer()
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

// ---------- Keamanan Akun ----------

/** The clock every account-security fixture is dated against. */
val NOW: Instant = Instant.parse("2026-10-18T03:00:00Z")

fun activeSession(
    id: String = "s-1",
    current: Boolean = false,
    vendor: String? = "Infinix",
    model: String? = "X6739",
    osName: String? = "Android",
    browserName: String? = null,
    ip: String? = "10.3.0.21",
) = ActiveSession(
    id = id,
    current = current,
    ip = ip,
    browserName = browserName,
    osName = osName,
    deviceType = "mobile",
    deviceVendor = vendor,
    deviceModel = model,
    signedInAt = NOW.minusSeconds(3 * 86_400),
    lastActiveAt = NOW.minusSeconds(3_600),
)

fun passkey(id: String = "pk-1", name: String? = "Laptop kantor", provider: String? = "Windows Hello") = Passkey(
    id = id,
    name = name,
    provider = provider,
    createdAt = NOW.minusSeconds(10 * 86_400),
    lastUsedAt = null,
)

fun linkedAccount(provider: LinkProvider = LinkProvider.GOOGLE, email: String? = "budi@gmail.com") =
    LinkedAccount(provider = provider, email = email, linkedAt = NOW)

fun historyEntry(id: String, method: SignInMethod? = SignInMethod.PASSWORD) = LoginHistoryEntry(
    id = id,
    ip = "10.3.0.21",
    country = "ID",
    browserName = null,
    osName = "Android",
    osVersion = "14",
    deviceType = "mobile",
    deviceVendor = "Infinix",
    deviceModel = "X6739",
    method = method,
    timestamp = NOW,
)

/**
 * Answers whatever the test set and records every write, so a test asserts both what the screen
 * showed and what it asked the server to do.
 */
class FakeAccountSecurityRepository : AccountSecurityRepository {

    var sessions: Resource<List<ActiveSession>> = Resource.Success(listOf(activeSession(current = true)))
    var passkeys: Resource<List<Passkey>?> = Resource.Success(emptyList())
    var linkedAccounts: Resource<List<LinkedAccount>?> = Resource.Success(emptyList())
    var writeAnswer: Resource<Unit> = Resource.Success(Unit)
    var renameAnswer: ((String, String) -> Resource<Passkey?>) = { id, name -> Resource.Success(passkey(id = id, name = name)) }
    var historyPages: (Int) -> Resource<LoginHistoryPage> = { Resource.Success(LoginHistoryPage(emptyList(), 0)) }

    val revokedSessions = mutableListOf<String>()
    var revokeOthersCalls = 0
        private set
    val renamed = mutableListOf<Pair<String, String>>()
    val deletedPasskeys = mutableListOf<String>()
    val requestedPages = mutableListOf<Int>()

    override fun getSessions() = flowOf(Resource.Loading(), sessions)

    override fun revokeSession(sessionId: String): Flow<Resource<Unit>> {
        revokedSessions += sessionId
        return flowOf(Resource.Loading(), writeAnswer)
    }

    override fun revokeOtherSessions(): Flow<Resource<Unit>> {
        revokeOthersCalls++
        return flowOf(Resource.Loading(), writeAnswer)
    }

    override fun getPasskeys() = flowOf(Resource.Loading(), passkeys)

    override fun renamePasskey(passkeyId: String, name: String): Flow<Resource<Passkey?>> {
        renamed += passkeyId to name
        return flowOf(Resource.Loading(), renameAnswer(passkeyId, name))
    }

    override fun deletePasskey(passkeyId: String): Flow<Resource<Unit>> {
        deletedPasskeys += passkeyId
        return flowOf(Resource.Loading(), writeAnswer)
    }

    override fun getLinkedAccounts() = flowOf(Resource.Loading(), linkedAccounts)

    override fun getLoginHistory(page: Int, limit: Int): Flow<Resource<LoginHistoryPage>> {
        requestedPages += page
        return flowOf(Resource.Loading(), historyPages(page))
    }
}
