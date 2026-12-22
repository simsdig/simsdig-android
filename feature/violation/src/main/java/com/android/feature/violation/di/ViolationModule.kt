package com.android.feature.violation.di

import com.android.feature.violation.data.remote.ViolationApiService
import com.android.feature.violation.data.repository.ViolationRepositoryImpl
import com.android.feature.violation.domain.repository.ViolationRepository
import com.android.feature.violation.domain.usecase.CreateViolationReportUseCase
import com.android.feature.violation.domain.usecase.DeleteViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetClassOptionsUseCase
import com.android.feature.violation.domain.usecase.GetOwnViolationPointsUseCase
import com.android.feature.violation.domain.usecase.GetReductionAchievementOptionsUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsDetailUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsUseCase
import com.android.feature.violation.domain.usecase.GetViolationReportDetailUseCase
import com.android.feature.violation.domain.usecase.GetViolationReportsUseCase
import com.android.feature.violation.domain.usecase.GetViolationTypesUseCase
import com.android.feature.violation.domain.usecase.RecordPointReductionUseCase
import com.android.feature.violation.domain.usecase.ReviewViolationReportUseCase
import com.android.feature.violation.domain.usecase.SearchViolationStudentsUseCase
import com.android.feature.violation.ui.create.ViolationCreateViewModel
import com.android.feature.violation.ui.detail.ViolationDetailViewModel
import com.android.feature.violation.ui.list.ViolationListViewModel
import com.android.feature.violation.ui.points.ViolationPointsViewModel
import com.android.feature.violation.ui.student.ViolationStudentViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val violationModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(ViolationApiService::class.java) }

    single<ViolationRepository> { ViolationRepositoryImpl(apiService = get()) }

    factory { GetViolationReportsUseCase(get()) }
    factory { GetViolationReportDetailUseCase(get()) }
    factory { GetViolationTypesUseCase(get()) }
    factory { SearchViolationStudentsUseCase(get()) }
    factory { CreateViolationReportUseCase(get()) }
    factory { DeleteViolationReportUseCase(get()) }
    factory { ReviewViolationReportUseCase(get()) }
    factory { GetStudentPointsUseCase(get()) }
    factory { GetStudentPointsDetailUseCase(get()) }
    factory { GetReductionAchievementOptionsUseCase(get()) }
    factory { RecordPointReductionUseCase(get()) }
    factory { GetClassOptionsUseCase(get()) }
    factory { GetOwnViolationPointsUseCase(get()) }

    viewModel { ViolationListViewModel(getReports = get(), sessionRepository = get()) }
    viewModel { ViolationCreateViewModel(get(), get(), get(), get(), get(named("uploadOkHttpClient")), get(), get()) }
    viewModel {
        ViolationDetailViewModel(
            savedStateHandle = get(),
            getReportDetail = get(),
            deleteReport = get(),
            reviewReport = get(),
            sessionRepository = get()
        )
    }
    viewModel {
        ViolationPointsViewModel(getStudentPoints = get(), getClassOptions = get(), sessionRepository = get())
    }
    viewModel {
        ViolationStudentViewModel(
            savedStateHandle = get(),
            getDetail = get(),
            getAchievementOptions = get(),
            recordReduction = get(),
            schoolTimeZone = get()
        )
    }
}
