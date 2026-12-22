package com.android.coreapp

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.access.Ability
import com.android.core.common.session.AuthPreferences
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.settings.GetSchoolSettingsUseCase
import com.android.core.common.settings.SchoolSettings
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.NotificationPage
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.domain.usecase.ClearNotificationsUseCase
import com.android.core.notification.domain.usecase.DeleteNotificationUseCase
import com.android.core.notification.domain.usecase.GetNotificationsUseCase
import com.android.core.notification.domain.usecase.MarkAllNotificationsReadUseCase
import com.android.core.notification.domain.usecase.MarkNotificationReadUseCase
import com.android.core.notification.push.PushNavigationEvent
import com.android.coreapp.crash.CrashReportKeys
import com.android.coreapp.ui.screen.home.HomeEffect
import com.android.coreapp.ui.screen.home.HomeViewModel
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewRelease
import com.android.coreapp.ui.screen.notification.NotificationEffect
import com.android.coreapp.ui.screen.notification.NotificationViewModel
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.usecase.GetMonthEntriesUseCase
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.usecase.GetOwnViolationPointsUseCase
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.TimeZone

// ---- fixtures ----------------------------------------------------------------------------------

fun currentUser(type: UserType = UserType.STUDENT) = CurrentUser(
    user = UserInfo(
        id = "user-1",
        name = "Fauzan",
        nickname = null,
        email = "fauzan@sman1samarinda.sch.id",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null,
    ),
    profile = UserProfile.General,
    type = type,
)

fun schoolSettings(
    appShortName: String = "SIMS",
    logoUrl: String? = "school/logo.png",
) = SchoolSettings(
    schoolName = "SMA Negeri 1 Samarinda",
    appShortName = appShortName,
    logoUrl = logoUrl,
    activeAcademicYear = "2026/2027",
)

fun announcement(
    id: String = "post-1",
    slug: String = "slug-$id",
) = Announcement(
    id = id,
    slug = slug,
    title = "Pengumuman $id",
    excerpt = "Ringkasan $id",
    coverImageUrl = null,
    pinned = false,
    publishedAt = "2026-08-27T02:00:00.000Z",
    category = null,
    tags = emptyList(),
)

/** Mirrors `:feature:jadwal`'s own builder, so a Beranda fixture reads like a Jadwal one. */
fun scheduleEntry(
    id: String = "schedule-1",
    dayOfWeek: Int = 1,
    order: Int = 1,
    subjectName: String = "Matematika",
) = ScheduleEntry(
    id = id,
    dayOfWeek = dayOfWeek,
    classId = "class-1",
    className = "XII IPA 1",
    grade = 12,
    subjectName = subjectName,
    subjectCode = "MTK",
    teacherName = "Sri Wahyuni",
    timeSlotName = "Jam ke-$order",
    startTime = "07:00",
    endTime = "07:45",
    order = order,
    academicPeriodName = "Ganjil 2026/2027",
)

fun calendarEntry(
    id: String = "entry-1",
    kind: EntryKind = EntryKind.EVENT,
    title: String = "Class Meeting",
    startDate: LocalDate,
    endDate: LocalDate = startDate,
) = CalendarEntry(
    id = id,
    kind = kind,
    title = title,
    startDate = startDate,
    endDate = endDate,
    target = null,
    hasStarted = false,
)

/** A punch waiting in the offline queue, tapped at [tappedAtMillis]. */
fun pendingPunch(
    isCheckIn: Boolean = true,
    slotId: String = "slot-1",
    tappedAtMillis: Long = System.currentTimeMillis(),
) = AttendancePendingPunch(
    clientRequestId = "punch-${if (isCheckIn) "in" else "out"}",
    slotId = slotId,
    isCheckIn = isCheckIn,
    latitude = null,
    longitude = null,
    accuracyMeters = null,
    note = null,
    localPhotoFilePath = null,
    queuedAtEpochMillis = tappedAtMillis,
    tapWallMillis = tappedAtMillis,
)

fun slotWindow() = SlotWindow(
    checkInOpenAt = "06:00",
    startAt = "07:00",
    checkInCloseAt = "08:00",
    checkOutOpenAt = "14:00",
    endAt = "15:00",
    checkOutCloseAt = "17:00",
    lateToleranceMinutes = 0,
    earlyLeaveToleranceMinutes = 0,
)

fun attendanceSlot(slotId: String = "slot-1") = AttendanceSlot(
    slotId = slotId,
    code = "DAILY",
    label = "Presensi Harian",
    kind = SlotKind.DAILY,
    requiresCheckOut = true,
    requiresGeofence = true,
    photoPolicy = PhotoPolicy.OPTIONAL,
    window = slotWindow(),
    state = SlotState.CHECK_IN,
    outcome = AttendanceOutcome.PRESENT,
    checkInAt = null,
    checkOutAt = null,
)

fun attendanceConfig(
    slots: List<AttendanceSlot> = listOf(attendanceSlot()),
    timeZone: String = "Asia/Makassar",
    holiday: AttendanceHoliday? = null,
) = AttendanceConfig(
    serverTime = "2026-08-27T02:00:00.000Z",
    timeZone = timeZone,
    holiday = holiday,
    zones = emptyList(),
    slots = slots,
    submittableStatuses = emptyList(),
)

/** A config copy saved at [savedAtMillis], whose server time is the same moment. */
fun savedAttendanceConfig(
    config: AttendanceConfig = attendanceConfig(),
    savedAtMillis: Long = System.currentTimeMillis(),
) = SavedAttendanceConfig(
    config = config.copy(serverTime = Instant.ofEpochMilli(savedAtMillis).toString()),
    receivedAt = ClockReading(wallMillis = savedAtMillis, elapsedMillis = 1L, bootCount = null),
)

fun whatsNewRelease(
    versionCode: Int = 9_999,
    versionName: String = "9.9.9",
) = WhatsNewRelease(
    versionCode = versionCode,
    versionName = versionName,
    title = "Ada yang baru di SIMSDIG",
    highlights = listOf("Satu hal baru."),
)

fun appNotification(
    id: String = "notif-1",
    type: PushNotificationType = PushNotificationType.LETTER_APPROVED,
    entityId: String = "letter-1",
    isRead: Boolean = false,
    createdAt: String = "2026-08-27T02:00:00.000Z",
) = AppNotification(
    id = id,
    type = type,
    title = "Surat disetujui",
    body = "Surat izin kamu disetujui",
    entityId = entityId,
    isRead = isRead,
    createdAt = createdAt,
)

fun notificationPage(
    items: List<AppNotification>,
    unreadCount: Int = items.count { !it.isRead },
) = NotificationPage(items = items, unreadCount = unreadCount)

/** [count] rows, ids `notif-1`.., so a page's size is what decides `isEndReached`. */
fun notifications(count: Int, isRead: Boolean = false, offset: Int = 0) =
    (1..count).map { appNotification(id = "notif-${it + offset}", isRead = isRead) }

// ---- android.util.Log --------------------------------------------------------------------------

/**
 * `:app` does not set `testOptions.unitTests.isReturnDefaultValues`, so `android.util.Log` is the
 * throwing stub AGP puts on the JVM classpath — and both ViewModels log on every failure branch.
 * Without this a test fails at the diagnostic instead of at its assertion.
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

// ---- process-wide singletons -------------------------------------------------------------------

/**
 * Empties [PushNavigationEvent]'s channel and puts [SchoolProvider] back to nothing.
 *
 * Both are `object`s, so they outlive the ViewModel that wrote to them and are handed straight to
 * the next test method in the same JVM. The channel is `Channel.BUFFERED`: an `open()` nobody read
 * is still sitting there. [PushInboxEvent][com.android.core.notification.push.PushInboxEvent] needs
 * no draining — it is a replay-less `MutableSharedFlow`, so an emission with no live collector is
 * dropped — but a *leaked* collector does survive, which is what cancelling `viewModelScope` in
 * [notificationTest]/[homeTest] is for.
 */
fun resetProcessWideState() = runBlocking {
    while (withTimeoutOrNull(25) { PushNavigationEvent.taps.first() } != null) {
        // keep draining until a receive times out, i.e. the channel is empty
    }
    SchoolProvider.setCurrentBaseUrl(null)
}

/** The next tap [PushNavigationEvent] is holding, or null when it is holding none. */
suspend fun nextPushTap(): PushMessage? =
    withTimeoutOrNull(1_000) { PushNavigationEvent.taps.first() }

// ---- scheduler plumbing ------------------------------------------------------------------------

/**
 * Collects everything a one-off effect flow emits from now on.
 *
 * Both effect channels are RENDEZVOUS (`Channel<T>()`), so a `trySend` with nobody waiting in
 * `receive()` is dropped on the floor. The collector has to be unconfined — it subscribes the
 * instant this returns — and it has to be attached before the scheduler is advanced, or an effect
 * raised from `init` is lost before any assertion can see it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

// ---- HomeViewModel harness ---------------------------------------------------------------------

/**
 * The eleven collaborators [HomeViewModel] takes, with answers a test can move.
 *
 * The defaults are the quiet case: a valid session, one attendance slot, no lessons, no calendar
 * entries, an empty offline queue, no announcements, and a what's-new marker already at this
 * build's version code — so nothing is written and no modal is raised unless a test asks for it.
 */
class HomeViewModelHarness {

    val syncSessionUseCase = mockk<SyncSessionUseCase>()
    val signOutUseCase = mockk<SignOutUseCase>()
    val sessionRepository = mockk<SessionRepository>(relaxed = true)
    val getCurrentUserUseCase = mockk<GetCurrentUserUseCase>()
    val getAttendanceConfigUseCase = mockk<GetAttendanceConfigUseCase>()
    val getSchoolSettingsUseCase = mockk<GetSchoolSettingsUseCase>()
    val getAnnouncementsUseCase = mockk<GetAnnouncementsUseCase>()
    val getSchedulesUseCase = mockk<GetSchedulesUseCase>()
    val authPreferences = mockk<AuthPreferences>(relaxed = true)
    val getMonthEntriesUseCase = mockk<GetMonthEntriesUseCase>()
    val offlineQueueStore = mockk<AttendanceOfflineQueueStore>()
    val getOwnViolationPointsUseCase = mockk<GetOwnViolationPointsUseCase>()

    /** What `observeAbility` watches; move it to change what the attendance widget is allowed. */
    val abilityFlow = MutableStateFlow(Ability.EMPTY)

    /** What `observeUserProfile` watches — the only writer of `userProfile` in the state. */
    val userProfileFlow = MutableStateFlow<String?>(null)

    var sessionAnswer: () -> Resource<CurrentUser> = { Resource.Success(currentUser()) }
    var currentUserAnswer: () -> Flow<Resource<CurrentUser>> =
        { flowOf(Resource.Loading(), Resource.Success(currentUser())) }
    var attendanceAnswer: () -> Flow<Resource<AttendanceConfig>> =
        { flowOf(Resource.Loading(), Resource.Success(attendanceConfig())) }
    var scheduleAnswer: () -> Flow<Resource<List<ScheduleEntry>>> =
        { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
    var announcementAnswer: () -> Flow<Resource<List<Announcement>>> =
        { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
    var settingsAnswer: () -> Flow<Resource<SchoolSettings>> =
        { flowOf(Resource.Loading(), Resource.Success(schoolSettings())) }
    var calendarAnswer: () -> Flow<Resource<List<CalendarEntry>>> =
        { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
    var violationPointsAnswer: () -> Flow<Resource<OwnViolationPoints?>> =
        { flowOf(Resource.Loading(), Resource.Success(OwnViolationPoints(totalPoints = 25, limit = 100))) }

    /** One entry per `GET /api/violations/me`, so "a teacher never sends it" is a countable fact. */
    val violationPointsCalls = mutableListOf<Unit>()

    /** The config copy Presensi saved on the phone, as `GetAttendanceConfigUseCase.saved` answers it. */
    var savedConfig: SavedAttendanceConfig? = null

    /** This account's offline punch queue, as `AttendanceOfflineQueueStore.getAll` answers it. */
    var queuedPunches: List<AttendancePendingPunch> = emptyList()

    /** How `getAll` answers; swap it to give successive reads different queues. */
    var queueAnswer: suspend () -> List<AttendancePendingPunch> = { queuedPunches }

    /** One `month to forceRefresh` per calendar read. */
    val calendarCalls = mutableListOf<Pair<YearMonth, Boolean>>()

    /** One entry per config read, so "the 30 s window was honoured" is a countable fact. */
    val attendanceCalls = mutableListOf<Unit>()

    /** One entry per timetable read, holding the `forceRefresh` it was asked with. */
    val scheduleCalls = mutableListOf<Boolean>()

    /** One `page to limit` per announcement read. */
    val announcementCalls = mutableListOf<Pair<Int, Int>>()
    val announcementRefreshes = mutableListOf<Boolean>()

    /** Everything the effect channel has emitted since the ViewModel was started. */
    val effects = mutableListOf<HomeEffect>()

    val built = mutableListOf<ViewModel>()

    init {
        every { sessionRepository.getAbilityFlow() } returns abilityFlow
        every { sessionRepository.getUserProfileFlow() } returns userProfileFlow
        coEvery { sessionRepository.getToken() } returns "session-token"
        coEvery { sessionRepository.getPermissions() } returns emptyList()
        coEvery { sessionRepository.getCachedUserName() } returns "Fauzan"
        coEvery { sessionRepository.getCachedUserEmail() } returns "fauzan@sman1samarinda.sch.id"
        coEvery { sessionRepository.getCachedUserType() } returns "STUDENT"

        coEvery { syncSessionUseCase(any()) } answers { sessionAnswer() }
        coEvery { signOutUseCase() } returns Resource.Success(true)
        every { getCurrentUserUseCase(any()) } answers { currentUserAnswer() }
        every { getAttendanceConfigUseCase() } answers {
            attendanceCalls += Unit
            attendanceAnswer()
        }
        every { getSchedulesUseCase(any()) } answers {
            scheduleCalls += firstArg<Boolean>()
            scheduleAnswer()
        }
        every { getAnnouncementsUseCase(any(), any(), any()) } answers {
            announcementCalls += firstArg<Int>() to secondArg<Int>()
            announcementRefreshes += thirdArg<Boolean>()
            announcementAnswer()
        }
        every { getSchoolSettingsUseCase() } answers { settingsAnswer() }
        every { getMonthEntriesUseCase(any(), any()) } answers {
            calendarCalls += firstArg<YearMonth>() to secondArg<Boolean>()
            calendarAnswer()
        }
        coEvery { getAttendanceConfigUseCase.saved() } coAnswers { savedConfig }
        every { getOwnViolationPointsUseCase() } answers {
            violationPointsCalls += Unit
            violationPointsAnswer()
        }
        coEvery { offlineQueueStore.getAll() } coAnswers { queueAnswer() }

        // Already at this build: `seenVersion >= currentVersion`, the one outcome that writes
        // nothing at all, so an unrelated test never trips the marker.
        coEvery { authPreferences.getWhatsNewSeenVersion() } returns BuildConfig.VERSION_CODE
    }

    fun create(): HomeViewModel = HomeViewModel(
        syncSessionUseCase = syncSessionUseCase,
        signOutUseCase = signOutUseCase,
        sessionRepository = sessionRepository,
        getCurrentUserUseCase = getCurrentUserUseCase,
        getAttendanceConfigUseCase = getAttendanceConfigUseCase,
        getSchoolSettingsUseCase = getSchoolSettingsUseCase,
        getAnnouncementsUseCase = getAnnouncementsUseCase,
        getSchedulesUseCase = getSchedulesUseCase,
        authPreferences = authPreferences,
        getMonthEntriesUseCase = getMonthEntriesUseCase,
        offlineQueueStore = offlineQueueStore,
        getOwnViolationPointsUseCase = getOwnViolationPointsUseCase,
    ).also { built += it }
}

/**
 * Builds the ViewModel, attaches the effect collector *before* the scheduler runs `init`, and then
 * lets `init`'s eight coroutines finish.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.startHome(harness: HomeViewModelHarness): HomeViewModel {
    val vm = harness.create()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        vm.effect.collect { harness.effects += it }
    }
    advanceUntilIdle()
    return vm
}

/**
 * `runTest`, plus the cleanup a process-wide singleton makes mandatory.
 *
 * The JVM runs in the config's zone ([attendanceConfig]'s Asia/Makassar) for the test, so the
 * phone's day and the school's day agree: Beranda asks for the agenda again when the config's zone
 * puts today on another date, which on a machine in another zone would add reads at some hours.
 */
fun HomeViewModelHarness.homeTest(body: suspend TestScope.() -> Unit) = runTest {
    val phoneZone = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Makassar"))
    try {
        body()
    } finally {
        built.forEach { it.viewModelScope.cancel() }
        TimeZone.setDefault(phoneZone)
    }
}

// ---- NotificationViewModel harness --------------------------------------------------------------

class NotificationViewModelHarness {

    val getNotifications = mockk<GetNotificationsUseCase>()
    val markRead = mockk<MarkNotificationReadUseCase>()
    val markAllRead = mockk<MarkAllNotificationsReadUseCase>()
    val deleteNotification = mockk<DeleteNotificationUseCase>()
    val clearNotifications = mockk<ClearNotificationsUseCase>()

    /** One `page to limit` per inbox read — what pins the reset, the paging and the retry. */
    val pageCalls = mutableListOf<Pair<Int, Int>>()

    /** Answers keyed on the page asked for, so page two can differ from page one. */
    var pageAnswer: (Int) -> Flow<Resource<NotificationPage>> = {
        flowOf(Resource.Loading(), Resource.Success(notificationPage(emptyList(), unreadCount = 0)))
    }

    val built = mutableListOf<ViewModel>()

    init {
        every { getNotifications(any(), any()) } answers {
            val page = firstArg<Int>()
            pageCalls += page to secondArg<Int>()
            pageAnswer(page)
        }
        coEvery { markRead(any(), any()) } returns true
        coEvery { markAllRead(any()) } returns true
        coEvery { deleteNotification(any()) } returns true
        coEvery { clearNotifications() } returns true
    }

    fun create(): NotificationViewModel = NotificationViewModel(
        getNotifications = getNotifications,
        markRead = markRead,
        markAllRead = markAllRead,
        deleteNotification = deleteNotification,
        clearNotifications = clearNotifications,
    ).also { built += it }
}

fun NotificationViewModelHarness.notificationTest(body: suspend TestScope.() -> Unit) = runTest {
    try {
        body()
    } finally {
        // Before the next test emits: the `init` collector on PushInboxEvent.arrivals would
        // otherwise still be live and would re-read the inbox through a mock that has moved on.
        built.forEach { it.viewModelScope.cancel() }
    }
}

/** Builds the inbox, records its effects, and lets `init`'s first page land. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.startInbox(
    harness: NotificationViewModelHarness,
): Pair<NotificationViewModel, List<NotificationEffect>> {
    val vm = harness.create()
    val effects = record(vm.effect)
    advanceUntilIdle()
    return vm to effects
}

const val CRASH_USER_ID = "user-7f3a"
const val CRASH_SCHOOL_URL = "https://sims.sman1samarinda.sch.id/"
const val CRASH_SCHOOL_HOST = "sims.sman1samarinda.sch.id"

/** Every key sent, in order, each call on its own, so a test reads exactly what reached Crashlytics. */
class RecordingCrashReportKeys : CrashReportKeys {

    sealed interface Sent {
        data class UserId(val id: String) : Sent
        data class School(val host: String) : Sent
    }

    val sent = mutableListOf<Sent>()

    override fun setUserId(id: String) {
        sent += Sent.UserId(id)
    }

    override fun setSchool(host: String) {
        sent += Sent.School(host)
    }
}
