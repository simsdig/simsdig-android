package com.android.feature.cbt.di

import com.android.feature.cbt.data.remote.CbtApiService
import com.android.feature.cbt.data.repository.CbtRepositoryImpl
import com.android.feature.cbt.domain.repository.CbtRepository
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.ui.examlist.ExamListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val cbtModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(CbtApiService::class.java) }

    single<CbtRepository> { CbtRepositoryImpl(apiService = get()) }

    factory { GetMyExamsUseCase(get()) }

    viewModel { ExamListViewModel(get()) }
}
