package com.android.feature.extracurricular.di

import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.data.repository.ExtracurricularRepositoryImpl
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularDetailUseCase
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularsUseCase
import com.android.feature.extracurricular.domain.usecase.GetMembershipStatusUseCase
import com.android.feature.extracurricular.domain.usecase.GetMyMembershipsUseCase
import com.android.feature.extracurricular.domain.usecase.JoinExtracurricularUseCase
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailViewModel
import com.android.feature.extracurricular.ui.list.ExtracurricularListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val extracurricularModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(ExtracurricularApiService::class.java) }

    single<ExtracurricularRepository> { ExtracurricularRepositoryImpl(apiService = get()) }

    // Reuse the shared DataStore<Preferences> (built in :core:common dataStoreModule).
    single { ExtracurricularJoinPreferences(dataStore = get()) }

    factory { GetExtracurricularsUseCase(get()) }
    factory { GetExtracurricularDetailUseCase(get()) }
    factory { JoinExtracurricularUseCase(get()) }
    factory { GetMembershipStatusUseCase(get()) }
    factory { GetMyMembershipsUseCase(get()) }

    // Args: getExtracurriculars, getMyMemberships, joinPreferences, getCurrentUser (from
    // :core:common userModule)
    viewModel { ExtracurricularListViewModel(get(), get(), get(), get()) }
    // Args: getDetail, join, getMembershipStatus, getCurrentUser (from :core:common
    // userModule), joinPreferences
    viewModel { ExtracurricularDetailViewModel(get(), get(), get(), get(), get()) }
}
