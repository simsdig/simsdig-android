package com.android.feature.attendance

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.AssetUrlResolver
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineCache
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.repository.AttendanceRepositoryImpl
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.AttendanceWeekDay
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.model.SubmittableStatus
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceWeekUseCase
import com.android.feature.attendance.domain.usecase.PeriodicTapUseCase
import com.android.feature.attendance.ui.AttendanceViewModel
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DeviceClock
import com.android.feature.attendance.util.LocationService
import com.android.feature.attendance.worker.AttendanceOfflineScheduler
import com.android.feature.attendance.worker.AttendancePeriodicReminderScheduler
import com.android.feature.attendance.worker.AttendancePunchNotifier
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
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
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Everything the `:feature:attendance` tests build their world out of — fixtures, fakes, and the one
 * harness that assembles [AttendanceViewModel] and its seventeen collaborators. Mirrors
 * `feature/jadwal`'s `JadwalTestData.kt`; nothing in here is a test.
 */

// ---- the day every test happens on -------------------------------------------------------------

/** The account the three DataStore-backed stores are scoped to. */
const val USER_ID = "user-1"

/**
 * The school's zone, deliberately not the device's.
 *
 * Every date the ViewModel derives — the day evidence is filed under, the day a confirmed punch
 * belongs to — is read in this zone off the server's clock. A fixture that let the device decide
 * would pass or fail depending on where the machine running it happens to be.
 */
const val SCHOOL_TIME_ZONE = "Asia/Makassar"

/** 09:00 WITA on [TODAY]. Mid-morning on purpose: nothing here is one timezone away from midnight. */
const val SERVER_TIME = "2026-07-31T01:00:00Z"

/** The calendar day [SERVER_TIME] falls on in [SCHOOL_TIME_ZONE]. */
const val TODAY = "2026-07-31"

/** 09:05 WITA — the stamp a check-in comes back with, and "09:05" once formatted. */
const val CHECK_IN_AT = "2026-07-31T01:05:00Z"

/** 16:00 WITA. */
const val CHECK_OUT_AT = "2026-07-31T08:00:00Z"

/** A fix inside [attendanceZone]'s polygon. */
const val INSIDE_LAT = -0.5000
const val INSIDE_LNG = 117.1500

/** A fix comfortably outside it — same city, wrong side of the fence. */
const val OUTSIDE_LAT = -0.6000
const val OUTSIDE_LNG = 117.3000

// ---- domain fixtures ---------------------------------------------------------------------------

fun slotWindow(
    checkInOpenAt: String? = "06:00",
    startAt: String? = "07:00",
    checkInCloseAt: String? = "09:00",
    checkOutOpenAt: String? = "15:00",
    endAt: String? = "16:00",
    checkOutCloseAt: String? = "18:00",
    lateToleranceMinutes: Int = 5,
    earlyLeaveToleranceMinutes: Int = 5,
    periodicTapIntervalMinutes: Int? = null
) = SlotWindow(
    checkInOpenAt = checkInOpenAt,
    startAt = startAt,
    checkInCloseAt = checkInCloseAt,
    checkOutOpenAt = checkOutOpenAt,
    endAt = endAt,
    checkOutCloseAt = checkOutCloseAt,
    lateToleranceMinutes = lateToleranceMinutes,
    earlyLeaveToleranceMinutes = earlyLeaveToleranceMinutes,
    periodicTapIntervalMinutes = periodicTapIntervalMinutes
)

/**
 * One obligation for today. [state] is the server's own verdict on what to offer — never re-derived
 * from [window], which is display copy.
 */
fun attendanceSlot(
    slotId: String = "slot-1",
    code: String = "DAILY",
    label: String = "Presensi Harian",
    kind: SlotKind = SlotKind.DAILY,
    requiresCheckOut: Boolean = true,
    requiresGeofence: Boolean = true,
    photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
    window: SlotWindow = slotWindow(),
    state: SlotState = SlotState.CHECK_IN,
    outcome: AttendanceOutcome? = null,
    checkInAt: String? = null,
    checkOutAt: String? = null,
    scheduleId: String = "schedule-1",
    schedules: List<AttendanceSchedule> = emptyList()
) = AttendanceSlot(
    slotId = slotId,
    code = code,
    label = label,
    kind = kind,
    requiresCheckOut = requiresCheckOut,
    requiresGeofence = requiresGeofence,
    photoPolicy = photoPolicy,
    window = window,
    state = state,
    outcome = outcome,
    checkInAt = checkInAt,
    checkOutAt = checkOutAt,
    groupId = slotId,
    scheduleId = scheduleId,
    schedules = schedules
)

/** A small square around ([INSIDE_LAT], [INSIDE_LNG]). */
fun attendanceZone(
    id: String = "zone-1",
    name: String = "Kampus A",
    points: List<GeofencePoint> = listOf(
        GeofencePoint(lat = -0.4990, lng = 117.1490),
        GeofencePoint(lat = -0.4990, lng = 117.1510),
        GeofencePoint(lat = -0.5010, lng = 117.1510),
        GeofencePoint(lat = -0.5010, lng = 117.1490)
    )
) = AttendanceZone(id = id, name = name, points = points)

fun submittableStatus(
    status: AttendanceOutcome = AttendanceOutcome.SICK,
    label: String = status.label,
    requiresEvidence: Boolean = true,
    allowsRange: Boolean = status != AttendanceOutcome.EXCUSED
) = SubmittableStatus(status = status, label = label, requiresEvidence = requiresEvidence, allowsRange = allowsRange)

/**
 * What `/me/config` offers a *student* to file (KB SG-A-12 rules 26 and 27): Izin and Sakit. Dinas
 * Luar and Cuti belong to teachers and staff, and the server leaves them out before the app ever
 * sees the list.
 */
fun studentStatuses() = listOf(
    submittableStatus(AttendanceOutcome.EXCUSED, requiresEvidence = true, allowsRange = false),
    submittableStatus(AttendanceOutcome.SICK, requiresEvidence = true, allowsRange = true)
)

/** The same list for a teacher: Dinas Luar and Cuti on top, Cuti with no photo by default (rule 89). */
fun teacherStatuses() = studentStatuses() + listOf(
    submittableStatus(AttendanceOutcome.OFFICIAL_DUTY, requiresEvidence = true, allowsRange = true),
    submittableStatus(AttendanceOutcome.LEAVE, requiresEvidence = false, allowsRange = true)
)

fun attendanceHoliday(
    date: String = TODAY,
    kind: HolidayKind = HolidayKind.NATIONAL_HOLIDAY,
    title: String = "Hari Kemerdekaan RI"
) = AttendanceHoliday(date = date, kind = kind, title = title)

fun attendanceConfig(
    serverTime: String = SERVER_TIME,
    timeZone: String = SCHOOL_TIME_ZONE,
    holiday: AttendanceHoliday? = null,
    zones: List<AttendanceZone> = listOf(attendanceZone()),
    slots: List<AttendanceSlot> = listOf(attendanceSlot()),
    submittableStatuses: List<SubmittableStatus> = studentStatuses(),
    allowCheckOutWithoutCheckIn: Boolean = false
) = AttendanceConfig(
    serverTime = serverTime,
    timeZone = timeZone,
    holiday = holiday,
    zones = zones,
    slots = slots,
    submittableStatuses = submittableStatuses,
    allowCheckOutWithoutCheckIn = allowCheckOutWithoutCheckIn
)

fun attendanceSchedule(
    scheduleId: String = "schedule-1",
    window: SlotWindow = slotWindow(),
    requiresCheckOut: Boolean = true,
    requiresGeofence: Boolean = true,
    photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
) = AttendanceSchedule(
    scheduleId = scheduleId,
    window = window,
    requiresCheckOut = requiresCheckOut,
    requiresGeofence = requiresGeofence,
    photoPolicy = photoPolicy
)

/**
 * A week as `/me/schedule` sends it: [schedules] on Monday to Friday unless [days] says otherwise,
 * nothing at the weekend. The group id is [attendanceSlot]'s default slot id.
 */
fun attendanceWeek(
    groupId: String? = "slot-1",
    groupName: String? = "Siswa",
    days: Map<DayOfWeek, List<AttendanceSchedule>> = (1..5).associate { DayOfWeek.of(it) to listOf(attendanceSchedule()) },
    holidays: List<AttendanceHoliday> = emptyList(),
    timeZone: String = SCHOOL_TIME_ZONE
) = AttendanceWeek(
    timeZone = timeZone,
    groupId = groupId,
    groupName = groupName,
    days = DayOfWeek.entries.map { day -> AttendanceWeekDay(day, days[day].orEmpty()) },
    holidays = holidays
)

fun attendanceRecord(
    id: String = "record-1",
    date: String = TODAY,
    slotId: String = "slot-1",
    outcome: AttendanceOutcome = AttendanceOutcome.PRESENT,
    checkInAt: String? = CHECK_IN_AT,
    checkOutAt: String? = null,
    isLate: Boolean = false,
    lateMinutes: Int = 0,
    isEarlyLeave: Boolean = false,
    earlyLeaveMinutes: Int = 0,
    missingCheckIn: Boolean = false,
    missingCheckOut: Boolean = false,
    workMinutes: Int? = null,
    note: String? = null,
    alreadyPresent: Boolean = false,
    statusSource: StatusSource = StatusSource.TAP,
    letterNumber: String? = null
) = AttendanceRecord(
    id = id,
    date = date,
    slotId = slotId,
    outcome = outcome,
    checkInAt = checkInAt,
    checkOutAt = checkOutAt,
    isLate = isLate,
    lateMinutes = lateMinutes,
    isEarlyLeave = isEarlyLeave,
    earlyLeaveMinutes = earlyLeaveMinutes,
    missingCheckIn = missingCheckIn,
    missingCheckOut = missingCheckOut,
    workMinutes = workMinutes,
    note = note,
    alreadyPresent = alreadyPresent,
    statusSource = statusSource,
    letterNumber = letterNumber
)

fun attendanceRecap(
    from: String = "2026-07-01",
    to: String = "2026-07-31",
    counts: Map<AttendanceOutcome, Int> = mapOf(
        AttendanceOutcome.PENDING to 1,
        AttendanceOutcome.PRESENT to 18,
        AttendanceOutcome.SICK to 2
    ),
    late: Int = 3,
    total: Int = 21
) = AttendanceRecap(from = from, to = to, counts = counts, late = late, total = total)

fun locationData(
    latitude: Double = INSIDE_LAT,
    longitude: Double = INSIDE_LNG,
    accuracy: Float = 10f,
    timestamp: Long = 0L,
    isMock: Boolean = false
) = LocationData(
    latitude = latitude,
    longitude = longitude,
    accuracy = accuracy,
    timestamp = timestamp,
    isMock = isMock
)

/** A fix that lands inside the fence. */
fun insideZone(): Resource<LocationData> = Resource.Success(locationData())

/** A fix that lands outside it — what the second judgement in submitPunch can disagree about. */
fun outsideZone(): Resource<LocationData> =
    Resource.Success(locationData(latitude = OUTSIDE_LAT, longitude = OUTSIDE_LNG))

/** What LocationService answers when it recognises a mock provider. */
fun mockLocation(): Resource<LocationData> = Resource.Error(
    LocationService.MOCK_LOCATION_ERROR_MESSAGE,
    locationData(isMock = true)
)

fun pendingPunch(
    clientRequestId: String = "queued-1",
    slotId: String = "slot-1",
    isCheckIn: Boolean = true,
    localPhotoFilePath: String? = null,
    queuedAtEpochMillis: Long = 0L,
    tap: ClockReading? = null,
    isClockChanged: Boolean = false
) = AttendancePendingPunch(
    clientRequestId = clientRequestId,
    slotId = slotId,
    isCheckIn = isCheckIn,
    latitude = INSIDE_LAT,
    longitude = INSIDE_LNG,
    accuracyMeters = 10f,
    note = null,
    localPhotoFilePath = localPhotoFilePath,
    queuedAtEpochMillis = queuedAtEpochMillis,
    tapWallMillis = tap?.wallMillis ?: 0L,
    tapElapsedMillis = tap?.elapsedMillis ?: 0L,
    tapBootCount = tap?.bootCount,
    isClockChanged = isClockChanged
)

fun failedPunch(
    clientRequestId: String = "failed-1",
    slotId: String = "slot-1",
    isCheckIn: Boolean = true,
    message: String? = "Presensi ditolak: jendela sudah tutup",
    photoFilePath: String? = null
) = AttendanceFailedPunch(
    clientRequestId = clientRequestId,
    slotId = slotId,
    isCheckIn = isCheckIn,
    note = null,
    photoFilePath = photoFilePath,
    message = message,
    queuedAtEpochMillis = 0L,
    failedAtEpochMillis = 0L
)

fun punchEvidence(
    date: String = TODAY,
    slotId: String = "slot-1",
    isCheckIn: Boolean = true,
    photoFilePath: String? = null,
    note: String? = null
) = AttendancePunchEvidence(
    date = date,
    slotId = slotId,
    isCheckIn = isCheckIn,
    photoFilePath = photoFilePath,
    note = note,
    recordedAtEpochMillis = 0L
)

// ---- fakes -------------------------------------------------------------------------------------

/**
 * Answers every call from a settable lambda and records what it was asked for.
 *
 * Both ViewModels are driven through the real use cases over this, which is also what covers the
 * five `emit(Loading); emit(repo.call())` wrappers without a test of their own.
 */
class FakeAttendanceRepository : AttendanceRepository {

    /** One entry per getHistory, holding the window and the page it was asked with. */
    data class HistoryQuery(val page: Int, val limit: Int, val from: String?, val to: String?)

    /** Answers the Nth (1-based) getConfig — the post-punch refetch is never the first load. */
    var configAnswer: (Int) -> Resource<AttendanceConfig> = { Resource.Success(attendanceConfig()) }

    /**
     * Holds the Nth (1-based) getConfig until the deferred completes — the difference between a load
     * that is merely queued and one that is genuinely in flight while a newer one overtakes it.
     */
    val configGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    var configCalls = 0
        private set

    /** What getSavedConfig answers — the copy the last successful config read left for this account. */
    var savedConfig: SavedAttendanceConfig? = null

    var checkInAnswer: (AttendancePunchRequest) -> Resource<AttendanceRecord> =
        { Resource.Success(attendanceRecord()) }
    var checkOutAnswer: (AttendancePunchRequest) -> Resource<AttendanceRecord> =
        { Resource.Success(attendanceRecord(checkOutAt = CHECK_OUT_AT)) }

    var punchGate: CompletableDeferred<Unit>? = null

    val checkInRequests = mutableListOf<AttendancePunchRequest>()
    val checkOutRequests = mutableListOf<AttendancePunchRequest>()

    var historyAnswer: (HistoryQuery) -> Resource<List<AttendanceRecord>> = { Resource.Success(emptyList()) }
    val historyQueries = mutableListOf<HistoryQuery>()

    /** Holds the read of the given page until the deferred completes — a page genuinely in flight. */
    val historyGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    var recapAnswer: (String, String) -> Resource<AttendanceRecap> =
        { from, to -> Resource.Success(attendanceRecap(from = from, to = to)) }
    val recapRanges = mutableListOf<Pair<String, String>>()

    var periodicTapAnswer: (PeriodicTapRequest) -> Resource<PeriodicTapResult> = {
        Resource.Success(
            PeriodicTapResult(occurredAt = SERVER_TIME, alreadyRecorded = false, requiredPeriods = 16, metPeriods = 1)
        )
    }
    val periodicTapRequests = mutableListOf<PeriodicTapRequest>()

    var submitAnswer: (AttendanceSubmissionRequest) -> Resource<List<AttendanceRecord>> = { request ->
        Resource.Success(
            listOf(
                attendanceRecord(
                    date = request.from,
                    outcome = request.status,
                    checkInAt = null,
                    statusSource = StatusSource.SELF
                )
            )
        )
    }
    val submitRequests = mutableListOf<AttendanceSubmissionRequest>()

    /** What getWeek answers; the default is the network being unreachable with nothing saved. */
    var weekAnswer: (LocalDate, LocalDate) -> Resource<AttendanceWeek> =
        { _, _ -> savedWeek?.let { Resource.Success(it) } ?: Resource.Error("Masalah koneksi internet", isOffline = true) }
    val weekRanges = mutableListOf<Pair<LocalDate, LocalDate>>()

    /** What getSavedWeek answers — the copy the last successful week read left for this account. */
    var savedWeek: AttendanceWeek? = null

    var cancelAnswer: (String) -> Resource<Unit> = { Resource.Success(Unit) }
    val cancelledDates = mutableListOf<String>()

    var exportAnswer: (YearMonth) -> Resource<AttendancePersonalExport> = { Resource.Error("Belum diatur") }
    val exportMonths = mutableListOf<YearMonth>()

    override suspend fun getExportRows(month: YearMonth): Resource<AttendancePersonalExport> {
        exportMonths += month
        return exportAnswer(month)
    }

    override suspend fun getConfig(): Resource<AttendanceConfig> {
        val call = ++configCalls
        configGates[call]?.await()
        return configAnswer(call)
    }

    override suspend fun checkIn(request: AttendancePunchRequest): Resource<AttendanceRecord> {
        checkInRequests += request
        punchGate?.await()
        return checkInAnswer(request)
    }

    override suspend fun checkOut(request: AttendancePunchRequest): Resource<AttendanceRecord> {
        checkOutRequests += request
        punchGate?.await()
        return checkOutAnswer(request)
    }

    override suspend fun getHistory(
        page: Int,
        limit: Int,
        from: String?,
        to: String?
    ): Resource<List<AttendanceRecord>> {
        val query = HistoryQuery(page = page, limit = limit, from = from, to = to)
        historyQueries += query
        historyGates[page]?.await()
        return historyAnswer(query)
    }

    override suspend fun getSavedConfig(): SavedAttendanceConfig? = savedConfig

    /** The whole month, asked through [getHistory] so [historyQueries] and [historyAnswer] cover it too. */
    override suspend fun getMonthHistory(month: YearMonth): Resource<List<AttendanceRecord>> =
        getHistory(page = 1, limit = 100, from = month.atDay(1).toString(), to = month.atEndOfMonth().toString())

    override suspend fun getWeek(from: LocalDate, to: LocalDate): Resource<AttendanceWeek> {
        weekRanges += from to to
        return weekAnswer(from, to)
    }

    override suspend fun getSavedWeek(): AttendanceWeek? = savedWeek

    override suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap> {
        recapRanges += from to to
        return recapAnswer(from, to)
    }

    override suspend fun periodicTap(request: PeriodicTapRequest): Resource<PeriodicTapResult> {
        periodicTapRequests += request
        punchGate?.await()
        return periodicTapAnswer(request)
    }

    override suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>> {
        submitRequests += request
        return submitAnswer(request)
    }

    override suspend fun cancelSubmission(date: String): Resource<Unit> {
        cancelledDates += date
        return cancelAnswer(date)
    }
}

/** Stands in for POST /presigned. */
class FakeUploadRepository : UploadRepository {

    var answer: (CreatePresigned) -> Resource<Presigned> = {
        Resource.Success(Presigned(uploadUrl = "https://s3.test/upload", key = "temp/ATTENDANCE/photo.jpg"))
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

/**
 * The real repository over [apiService], keeping its offline copies in memory for [userId] — what
 * every repository test builds. [schoolTimeZone] is where the zone it answers with lands, and
 * [clock] stands in for the phone's clocks when a config arrives.
 */
fun attendanceRepository(
    apiService: AttendanceApiService,
    offlineCache: AttendanceOfflineCache = AttendanceOfflineCache(InMemoryPreferences()) { USER_ID },
    schoolTimeZone: SchoolTimeZone = SchoolTimeZone(school = { null }),
    clock: () -> ClockReading = { ClockReading(wallMillis = 0L, elapsedMillis = 0L, bootCount = null) }
) = AttendanceRepositoryImpl(
    apiService = apiService,
    offlineCache = offlineCache,
    readClock = clock,
    schoolTimeZone = schoolTimeZone
)

// ---- the ViewModel under test ------------------------------------------------------------------

/**
 * Assembles [AttendanceViewModel] over the fakes above.
 *
 * The three DataStore-backed stores are built for real on top of [InMemoryPreferences] rather than
 * mocked: what a punch queues and what evidence it files are assertions about the stores' contents,
 * not about which method was called. What stays a mock is what needs a real Context — the photo
 * directory, the notification tray and WorkManager.
 */
class AttendanceViewModelHarness {

    val repository = FakeAttendanceRepository()
    val uploadRepository = FakeUploadRepository()
    val preferences = InMemoryPreferences()

    val photoFileStore = mockk<AttendancePhotoFileStore>(relaxed = true)
    val offlineQueueStore = AttendanceOfflineQueueStore(preferences) { USER_ID }
    val evidenceStore = AttendanceEvidenceStore(preferences, photoFileStore) { USER_ID }
    val failedPunchStore = AttendanceFailedPunchStore(preferences, photoFileStore) { USER_ID }
    val punchNotifier = mockk<AttendancePunchNotifier>(relaxed = true)
    val offlineScheduler = mockk<AttendanceOfflineScheduler>(relaxed = true)
    val periodicReminderScheduler = mockk<AttendancePeriodicReminderScheduler>(relaxed = true)
    val sessionRepository = mockk<SessionRepository>(relaxed = true)

    /**
     * What the phone's clocks read, call by call. The default moves both clocks together, a second
     * apart — an honest phone. A test sets the clock by hand by making the wall clock jump alone.
     */
    var clockAnswer: (Int) -> ClockReading = { call ->
        ClockReading(wallMillis = 1_785_459_600_000L + call * 1_000L, elapsedMillis = 50_000_000L + call * 1_000L, bootCount = 7)
    }
    var clockCalls = 0
        private set
    private val deviceClock = mockk<DeviceClock>()

    private val locationService = mockk<LocationService>()
    private val okHttpClient = mockk<OkHttpClient>()

    /** What getCachedUserType answers — [com.android.feature.attendance.ui.AttendanceRole]'s only input. */
    var userType: String? = "STUDENT"
    var userName: String? = "Budi"

    /** The path photoFileStore.save hands back for a captured photo. */
    var savedPhotoPath = "/photos/captured.jpg"

    /**
     * Answers the Nth (1-based) getCurrentLocation. The fix already on screen and the fresh one
     * submitPunch takes are two different calls, and they are allowed to disagree.
     */
    var locationAnswer: (Int) -> Resource<LocationData> = { insideZone() }

    var locationCalls = 0
        private set

    /** Whether the PUT to the presigned URL succeeds. */
    var uploadSucceeds = true

    /** One entry per PUT actually attempted. */
    val uploadedUrls = mutableListOf<String>()

    /** Every ViewModel this harness has built, so [attendanceTest] can shut their scopes down. */
    val built = mutableListOf<AttendanceViewModel>()

    init {
        coEvery { sessionRepository.getCachedUserType() } answers { userType }
        coEvery { sessionRepository.getCachedUserName() } answers { userName }
        coEvery { sessionRepository.getCachedUserId() } returns USER_ID
        coEvery { locationService.getCurrentLocation() } answers { locationAnswer(++locationCalls) }
        every { deviceClock.read() } answers { clockAnswer(++clockCalls) }
        every { photoFileStore.save(any()) } answers { savedPhotoPath }
        every { okHttpClient.newCall(any()) } answers {
            val request = firstArg<Request>()
            uploadedUrls += request.url.toString()
            mockk<Call> { every { execute() } returns httpResponse(request, if (uploadSucceeds) 200 else 500) }
        }
    }

    fun build(): AttendanceViewModel = AttendanceViewModel(
        locationService = locationService,
        clockInUseCase = ClockInUseCase(repository),
        clockOutUseCase = ClockOutUseCase(repository),
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
        getAttendanceWeekUseCase = GetAttendanceWeekUseCase(repository),
        getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
        uploadOkHttpClient = okHttpClient,
        sessionRepository = sessionRepository,
        photoFileStore = photoFileStore,
        offlineQueueStore = offlineQueueStore,
        evidenceStore = evidenceStore,
        failedPunchStore = failedPunchStore,
        punchNotifier = punchNotifier,
        offlineScheduler = offlineScheduler,
        periodicTapUseCase = PeriodicTapUseCase(repository),
        deviceClock = deviceClock,
        periodicReminderScheduler = periodicReminderScheduler,
        cancelAttendanceSubmissionUseCase = CancelAttendanceSubmissionUseCase(repository),
        resolveAssetUrl = ResolveAssetUrlUseCase(object : AssetUrlResolver {
            override suspend fun resolve(reference: String): Resource<String> = Resource.Success("https://files.test/$reference")
        })
    ).also { built += it }

    private fun httpResponse(request: Request, code: Int): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code < 400) "OK" else "Server Error")
        .body("".toResponseBody(null))
        .build()
}

// ---- scheduler + logging plumbing --------------------------------------------------------------

/**
 * Collects everything the effect flow emits from now on.
 *
 * The collector has to be unconfined, or the emission and the assertion never meet. Unlike the
 * other features' channels this one is `Channel.BUFFERED` on purpose — two signals sent back to
 * back (the punch toast, then the late-warning dialog) must both arrive — so this list is also what
 * pins that they do.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * `runTest`, plus the one piece of cleanup this ViewModel makes mandatory.
 *
 * `init` starts a `while (isActive) { … delay(1000) }` ticker in `viewModelScope`, which is not a
 * child of the test's scope. `runTest` ends by draining the scheduler until it is idle — something a
 * ticker that reschedules itself every second never allows — so the test spins forever *after* its
 * last assertion has already passed, and reports nothing at all. Cancelling the scope is what a
 * cleared ViewModel does anyway; the ticker is simply the thing that makes forgetting it fatal.
 */
fun AttendanceViewModelHarness.attendanceTest(body: suspend TestScope.() -> Unit) = runTest {
    try {
        body()
    } finally {
        built.forEach { it.viewModelScope.cancel() }
    }
}

/**
 * Hands the scheduler whatever is ready to run right now, and never `advanceUntilIdle()`.
 *
 * Same ticker, seen from inside a test: the scheduler never runs out of work, so anything that waits
 * for it to would wait forever.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.settle() {
    testScheduler.runCurrent()
}

/**
 * Runs the scheduler until [until] holds.
 *
 * `uploadPhoto` hops onto `Dispatchers.IO` — a real thread pool no test dispatcher owns — so its
 * result lands at a real moment rather than a scheduled one, and [settle] on its own can return
 * before there is anything to resume. This keeps offering the scheduler until the state under test
 * has actually settled, and says so rather than hanging when it never does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.settleUntil(timeoutMillis: Long = 5_000, until: () -> Boolean) {
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    while (true) {
        testScheduler.runCurrent()
        if (until()) return
        check(System.nanoTime() < deadline) { "the state under test never settled within ${timeoutMillis}ms" }
        Thread.sleep(2)
    }
}

/**
 * `android.util.Log` is a throwing stub on the JVM classpath and the ViewModel logs on most
 * branches, so an unstubbed diagnostic fails the test somewhere other than at its assertion.
 */
fun silenceAndroidLog() {
    mockkStatic(Log::class)
    every { Log.v(any(), any<String>()) } returns 0
    every { Log.d(any(), any<String>()) } returns 0
    every { Log.i(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>(), any()) } returns 0
    every { Log.e(any(), any<String>()) } returns 0
    every { Log.e(any(), any<String>(), any()) } returns 0
}
