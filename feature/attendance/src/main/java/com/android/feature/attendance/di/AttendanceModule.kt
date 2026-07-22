package com.android.feature.attendance.di

import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.AttendanceSessionApiService
import com.android.feature.attendance.data.repository.AttendanceRepositoryImpl
import com.android.feature.attendance.data.repository.AttendanceSessionRepositoryImpl
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.repository.AttendanceSessionRepository
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceSummaryUseCase
import com.android.feature.attendance.domain.usecase.GetTodayAttendanceUseCase
import com.android.feature.attendance.domain.usecase.VerifyAttendanceSessionUseCase
import com.android.feature.attendance.ui.AttendanceViewModel
import com.android.feature.attendance.ui.history.AttendanceHistoryViewModel
import com.android.feature.attendance.ui.scan.AttendanceScanViewModel
import com.android.feature.attendance.util.LocationService
import com.android.core.common.session.SessionRepository
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the attendance feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * and consumes the shared kernel (session + upload/presigned) from :core:common — no compile
 * dependency on :data / :domain / :core:network. The attendance ViewModel keeps its exact
 * constructor graph, including the auth-stripped `named("uploadOkHttpClient")` client for the
 * presigned photo PUT and the [SessionRepository] used to resolve the cached user type. The GPS
 * [LocationService] is created with the Android context.
 */
val attendanceModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AttendanceApiService::class.java) }
    single { get<Retrofit>(qualifier = named("retrofit")).create(AttendanceSessionApiService::class.java) }

    single<AttendanceRepository> { AttendanceRepositoryImpl(apiService = get()) }
    single<AttendanceSessionRepository> { AttendanceSessionRepositoryImpl(apiService = get()) }

    single { LocationService(androidContext()) }

    factory { ClockInUseCase(get()) }
    factory { ClockOutUseCase(get()) }
    factory { GetAttendanceRecordsUseCase(get()) }
    factory { GetAttendanceSummaryUseCase(get()) }
    factory { GetTodayAttendanceUseCase(get()) }
    factory { VerifyAttendanceSessionUseCase(get()) }

    viewModel<AttendanceViewModel> {
        AttendanceViewModel(get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient")), get<SessionRepository>())
    }

    viewModel { AttendanceHistoryViewModel(get()) }
    viewModel { AttendanceScanViewModel(get()) }
}
