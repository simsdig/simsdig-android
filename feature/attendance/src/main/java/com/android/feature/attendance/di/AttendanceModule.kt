package com.android.feature.attendance.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.AttendanceSessionApiService
import com.android.feature.attendance.data.repository.AttendanceRepositoryImpl
import com.android.feature.attendance.data.repository.AttendanceSessionRepositoryImpl
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.repository.AttendanceSessionRepository
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceSummaryUseCase
import com.android.feature.attendance.domain.usecase.VerifyAttendanceSessionUseCase
import com.android.feature.attendance.ui.AttendanceViewModel
import com.android.feature.attendance.ui.history.AttendanceHistoryViewModel
import com.android.feature.attendance.ui.scan.AttendanceScanViewModel
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.LocationService
import com.android.feature.attendance.worker.AttendanceOfflineScheduler
import com.android.feature.attendance.worker.AttendanceWorkerFactory
import com.android.core.common.session.SessionRepository
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

private val Context.attendanceQueueDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_offline_queue")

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
    single { get<Retrofit>(qualifier = named("retrofit")).create(AttendanceApiService::class.java) }
    single { get<Retrofit>(qualifier = named("retrofit")).create(AttendanceSessionApiService::class.java) }

    single<AttendanceRepository> { AttendanceRepositoryImpl(apiService = get()) }
    single<AttendanceSessionRepository> { AttendanceSessionRepositoryImpl(apiService = get()) }

    single { LocationService(androidContext()) }

    // Offline punch queue
    single(named("attendanceQueueDataStore")) { androidContext().attendanceQueueDataStore }
    single { AttendanceOfflineQueueStore(get(named("attendanceQueueDataStore"))) }
    single { AttendancePhotoFileStore(androidContext()) }
    single { AttendanceOfflineScheduler(androidContext()) }
    single { AttendanceWorkerFactory() }

    factory { ClockInUseCase(get()) }
    factory { ClockOutUseCase(get()) }
    factory { GetAttendanceRecordsUseCase(get()) }
    factory { GetAttendanceSummaryUseCase(get()) }
    factory { GetAttendanceConfigUseCase(get()) }
    factory { VerifyAttendanceSessionUseCase(get()) }

    viewModel<AttendanceViewModel> {
        AttendanceViewModel(
            locationService = get(),
            clockInUseCase = get(),
            clockOutUseCase = get(),
            getAttendanceConfigUseCase = get(),
            createPresignedUrlUseCase = get(),
            uploadOkHttpClient = get(named("uploadOkHttpClient")),
            sessionRepository = get<SessionRepository>(),
            photoFileStore = get(),
            offlineQueueStore = get(),
            offlineScheduler = get()
        )
    }

    viewModel { AttendanceHistoryViewModel(get()) }
    viewModel { AttendanceScanViewModel(get()) }
}
