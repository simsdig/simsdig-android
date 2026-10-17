package com.android.feature.attendance.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineCache
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.repository.AttendanceRepositoryImpl
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceExportUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecapUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceWeekUseCase
import com.android.feature.attendance.domain.usecase.PeriodicTapUseCase
import com.android.feature.attendance.domain.usecase.SubmitAttendanceStatusUseCase
import com.android.feature.attendance.ui.AttendanceViewModel
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailViewModel
import com.android.feature.attendance.ui.history.AttendanceHistoryViewModel
import com.android.feature.attendance.ui.submission.AttendanceSubmissionViewModel
import com.android.feature.attendance.util.AttendanceEvidenceUploader
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DeviceClock
import com.android.feature.attendance.util.LocationService
import com.android.feature.attendance.util.export.AttendanceExportFileWriter
import com.android.feature.attendance.util.export.AttendanceExportWriter
import com.android.feature.attendance.worker.AttendanceOfflineScheduler
import com.android.feature.attendance.worker.AttendancePeriodicReminderScheduler
import com.android.feature.attendance.worker.AttendancePunchNotifier
import com.android.feature.attendance.worker.AttendanceWorkerFactory
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SignOutCleanup
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

private val Context.attendanceQueueDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_offline_queue")

// Separate from the queue: the queue empties as punches land, while this outlives them by a day so
// the screen can show what was sent. Mixing them in one file would make "clear the queue" ambiguous.
private val Context.attendanceEvidenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_punch_evidence")

// Separate again, and for the opposite reason: a refused replay must not be cleared by anything that
// clears the queue or prunes yesterday's evidence — it survives until the reader acknowledges it.
private val Context.attendanceFailedPunchDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_failed_punches")

// Copies of what the server last answered, for opening offline (SG-199). Its own file because it is
// emptied whole on sign-out, which nothing holding an unsent punch may be.
private val Context.attendanceOfflineCacheDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_offline_cache")

/**
 * Koin wiring for the attendance feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * and consumes the shared kernel (session + upload/presigned) from :core:common — no compile
 * dependency on :data / :domain / :core:network. The attendance ViewModel keeps its exact
 * constructor graph, including the auth-stripped `named("uploadOkHttpClient")` client for the
 * presigned photo PUT and the [SessionRepository] used to resolve the cached user type. The GPS
 * [LocationService] is created with the Android context. [AttendanceWorkerFactory] is exposed
 * here (not registered with WorkManager itself — `:app`'s `Configuration.Provider` does that) so
 * a plain Koin `get()` from `CoreApplication` can hand it to `Configuration.Builder`.
 */
val attendanceModule = module {
    /**
     * The shared Retrofit, re-bound to a shorter-fused client.
     *
     * Nothing this screen asks for is big or slow by nature — a day's config, a handful of rows, a
     * month's totals — so the shared client's 30-second sockets are pure waiting when the server is
     * unreachable. Paired with the retry in [com.android.feature.attendance.data.repository.retryWithBackoff],
     * they set the floor on how long someone stares at a spinner before being told anything: ~93
     * seconds at the old three-attempts-times-thirty-seconds, ~31 now.
     *
     * Scoped to this feature rather than lowered in :core:network, where the same numbers also cover
     * exports and other genuinely long calls that would start failing under a 15-second read.
     */
    single(named("attendanceRetrofit")) {
        get<Retrofit>(qualifier = named("retrofit")).newBuilder()
            .client(
                get<OkHttpClient>().newBuilder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
            )
            .build()
    }

    single {
        get<Retrofit>(qualifier = named("attendanceRetrofit")).create(AttendanceApiService::class.java)
    }

    single<AttendanceRepository> {
        val deviceClock = get<DeviceClock>()
        AttendanceRepositoryImpl(
            apiService = get(),
            offlineCache = get(),
            readClock = { deviceClock.read() }
        )
    }

    // The last config and every history month read, per account (SG-199). Bound as a SignOutCleanup
    // too, so :core:common's sign-out deletes it without knowing this feature exists.
    single(named("attendanceOfflineCacheDataStore")) { androidContext().attendanceOfflineCacheDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceOfflineCache(
            dataStore = get(named("attendanceOfflineCacheDataStore")),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    } bind SignOutCleanup::class

    single { LocationService(androidContext()) }

    // All three stores below hold punches one account made, so each keys its blob by the signed-in
    // user — see UserScopedKey. The id is read per call rather than captured, so one singleton
    // store serves whoever is signed in now, including inside a worker that outlives the session
    // that filled the queue.

    // Offline punch queue
    single(named("attendanceQueueDataStore")) { androidContext().attendanceQueueDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceOfflineQueueStore(
            dataStore = get(named("attendanceQueueDataStore")),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    }
    single { AttendancePhotoFileStore(androidContext()) }

    // Evidence kept for today's punches (photo + note + declared status) — see AttendancePunchEvidence.
    single(named("attendanceEvidenceDataStore")) { androidContext().attendanceEvidenceDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceEvidenceStore(
            dataStore = get(named("attendanceEvidenceDataStore")),
            photoFileStore = get(),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    }
    // Punches the server refused on replay, kept until acknowledged — see AttendanceFailedPunch.
    single(named("attendanceFailedPunchDataStore")) { androidContext().attendanceFailedPunchDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceFailedPunchStore(
            dataStore = get(named("attendanceFailedPunchDataStore")),
            photoFileStore = get(),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    }
    single { AttendancePunchNotifier(androidContext()) }
    single { AttendanceOfflineScheduler(androidContext()) }
    single { AttendancePeriodicReminderScheduler(androidContext()) }
    single { AttendanceWorkerFactory() }
    single { DeviceClock(androidContext()) }
    single { AttendanceEvidenceUploader(get(), get(named("uploadOkHttpClient"))) }

    factory { ClockInUseCase(get()) }
    factory { ClockOutUseCase(get()) }
    factory { GetAttendanceRecordsUseCase(get()) }
    factory { GetAttendanceRecapUseCase(get()) }
    factory { GetAttendanceConfigUseCase(get()) }
    factory { GetAttendanceWeekUseCase(get()) }
    factory { PeriodicTapUseCase(get()) }
    factory { SubmitAttendanceStatusUseCase(get()) }
    factory { CancelAttendanceSubmissionUseCase(get()) }

    viewModel<AttendanceViewModel> {
        AttendanceViewModel(
            locationService = get(),
            clockInUseCase = get(),
            clockOutUseCase = get(),
            getAttendanceConfigUseCase = get(),
            getAttendanceWeekUseCase = get(),
            getAttendanceRecordsUseCase = get(),
            createPresignedUrlUseCase = get(),
            uploadOkHttpClient = get(named("uploadOkHttpClient")),
            sessionRepository = get<SessionRepository>(),
            photoFileStore = get(),
            offlineQueueStore = get(),
            evidenceStore = get(),
            failedPunchStore = get(),
            punchNotifier = get(),
            offlineScheduler = get(),
            periodicTapUseCase = get(),
            deviceClock = get(),
            periodicReminderScheduler = get(),
            cancelAttendanceSubmissionUseCase = get(),
            resolveAssetUrl = get()
        )
    }

    factory { GetAttendanceExportUseCase(get()) }
    single<AttendanceExportWriter> { AttendanceExportFileWriter(androidContext()) }

    viewModel {
        AttendanceHistoryViewModel(
            getAttendanceRecordsUseCase = get(),
            getAttendanceConfigUseCase = get(),
            getAttendanceExportUseCase = get(),
            exportWriter = get()
        )
    }

    viewModel {
        val evidenceStore = get<AttendanceEvidenceStore>()
        AttendanceHistoryDetailViewModel(
            savedStateHandle = get(),
            getAttendanceRecordsUseCase = get(),
            getAttendanceConfigUseCase = get(),
            cancelAttendanceSubmissionUseCase = get(),
            resolveAssetUrl = get(),
            evidenceForDate = { date -> evidenceStore.getForDate(date) }
        )
    }

    viewModel {
        AttendanceSubmissionViewModel(
            getAttendanceConfigUseCase = get(),
            getAttendanceRecordsUseCase = get(),
            submitAttendanceStatusUseCase = get(),
            cancelAttendanceSubmissionUseCase = get(),
            evidenceUploader = get()
        )
    }
}
