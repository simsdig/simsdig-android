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

private val Context.attendanceEvidenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_punch_evidence")

// A refused replay must survive queue clears and evidence pruning until the reader acknowledges it.
private val Context.attendanceFailedPunchDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_failed_punches")

private val Context.attendanceOfflineCacheDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_offline_cache")

val attendanceModule = module {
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
            readClock = { deviceClock.read() },
            schoolTimeZone = get()
        )
    }

    single(named("attendanceOfflineCacheDataStore")) { androidContext().attendanceOfflineCacheDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceOfflineCache(
            dataStore = get(named("attendanceOfflineCacheDataStore")),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    } bind SignOutCleanup::class

    single { LocationService(androidContext()) }

    single(named("attendanceQueueDataStore")) { androidContext().attendanceQueueDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceOfflineQueueStore(
            dataStore = get(named("attendanceQueueDataStore")),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    }
    single { AttendancePhotoFileStore(androidContext()) }

    single(named("attendanceEvidenceDataStore")) { androidContext().attendanceEvidenceDataStore }
    single {
        val sessionRepository = get<SessionRepository>()
        AttendanceEvidenceStore(
            dataStore = get(named("attendanceEvidenceDataStore")),
            photoFileStore = get(),
            currentUserId = { sessionRepository.getCachedUserId() }
        )
    }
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
