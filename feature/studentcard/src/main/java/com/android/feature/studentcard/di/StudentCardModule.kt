package com.android.feature.studentcard.di

import com.android.feature.studentcard.data.remote.StudentCardApiService
import com.android.feature.studentcard.data.repository.StudentCardRepositoryImpl
import com.android.feature.studentcard.domain.repository.StudentCardRepository
import com.android.feature.studentcard.domain.usecase.GetStudentCardEligibilityUseCase
import com.android.feature.studentcard.domain.usecase.GetStudentCardUseCase
import com.android.feature.studentcard.ui.card.StudentCardViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val studentCardModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(StudentCardApiService::class.java) }

    single<StudentCardRepository> { StudentCardRepositoryImpl(apiService = get()) }

    factory { GetStudentCardEligibilityUseCase(get()) }
    factory { GetStudentCardUseCase(get()) }

    viewModel { StudentCardViewModel(get(), get()) }
}
