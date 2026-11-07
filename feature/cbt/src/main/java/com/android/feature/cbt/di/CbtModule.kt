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
    single { get<Retrofit>(qualifier = named("retrofit")).create(CbtApiService::class.java) }

    single<CbtRepository> { CbtRepositoryImpl(apiService = get()) }
    single { CbtDevicePreferences(dataStore = get()) }
    single { LocationService(androidContext()) }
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
            serverClock = get(),
        )
    }
}
