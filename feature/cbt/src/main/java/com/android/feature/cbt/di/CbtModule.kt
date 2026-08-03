package com.android.feature.cbt.di

import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.remote.CbtApiService
import com.android.feature.cbt.data.repository.CbtRepositoryImpl
import com.android.feature.cbt.domain.repository.CbtRepository
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.GetMicrophoneStateUseCase
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.domain.usecase.ReportAppSwitchUseCase
import com.android.feature.cbt.domain.usecase.ReportExamLocationUseCase
import com.android.feature.cbt.domain.usecase.ReportIntegrityViolationUseCase
import com.android.feature.cbt.domain.usecase.SaveExamAnswersUseCase
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.SubmitExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.UploadAudioChunkUseCase
import com.android.feature.cbt.domain.usecase.UploadCameraFrameUseCase
import com.android.feature.cbt.ui.examdetail.ExamDetailViewModel
import com.android.feature.cbt.ui.examlist.ExamListViewModel
import com.android.feature.cbt.ui.examresult.ExamResultViewModel
import com.android.feature.cbt.ui.examrunner.ExamRunnerViewModel
import com.android.feature.cbt.ui.examstart.ExamStartViewModel
import com.android.feature.cbt.util.DeviceIntegrityChecker
import com.android.feature.cbt.util.ExamStartIntegrityGate
import com.android.feature.cbt.util.LocationService
import com.android.feature.cbt.util.PlayIntegrityProvider
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val cbtModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(CbtApiService::class.java) }

    single<CbtRepository> { CbtRepositoryImpl(apiService = get()) }
    // Reuses the shared DataStore<Preferences> instance from core.common.di.dataStoreModule.
    single { CbtDevicePreferences(dataStore = get()) }
    // GPS fix for exam location reporting (AND-53), same as feature/attendance's wiring.
    single { LocationService(androidContext()) }
    // Device-integrity checks (AND-64/AND-65) and the Play Integrity handshake (AND-66) — both
    // Context-backed utilities, wired exactly like LocationService above. PlayIntegrityProvider is a
    // singleton because it caches the Standard API's expensive one-off warm-up.
    single { DeviceIntegrityChecker(androidContext()) }
    single { PlayIntegrityProvider(androidContext()) }
    single { ExamStartIntegrityGate(checker = get(), playIntegrity = get()) }

    factory { GetMyExamsUseCase(get()) }
    factory { GetExamDetailUseCase(get()) }
    factory { StartExamAttemptUseCase(get()) }
    factory { GetExamAttemptUseCase(get()) }
    factory { SaveExamAnswersUseCase(get()) }
    factory { SubmitExamAttemptUseCase(get()) }
    factory { ReportAppSwitchUseCase(get()) }
    factory { UploadCameraFrameUseCase(get()) }
    factory { GetMicrophoneStateUseCase(get()) }
    factory { UploadAudioChunkUseCase(get()) }
    factory { ReportExamLocationUseCase(get()) }
    factory { ReportIntegrityViolationUseCase(get()) }

    viewModel { ExamListViewModel(get()) }
    viewModel {
        ExamDetailViewModel(
            getExamDetail = get(),
            startExamAttempt = get(),
            devicePreferences = get(),
            locationService = get(),
            integrityGate = get(),
        )
    }
    viewModel {
        ExamStartViewModel(
            startExamAttempt = get(),
            devicePreferences = get(),
            locationService = get(),
            integrityGate = get(),
        )
    }
    viewModel { ExamResultViewModel(getExamAttempt = get(), getExamDetail = get()) }
    viewModel {
        ExamRunnerViewModel(
            getExamAttempt = get(),
            getExamDetail = get(),
            saveExamAnswers = get(),
            submitExamAttempt = get(),
            reportAppSwitch = get(),
            uploadCameraFrame = get(),
            getMicrophoneState = get(),
            uploadAudioChunk = get(),
            reportExamLocation = get(),
            locationService = get(),
            reportIntegrityViolation = get(),
            integrityChecker = get(),
        )
    }
}
