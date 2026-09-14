package com.android.feature.letter.di

import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.repository.LetterRepositoryImpl
import com.android.feature.letter.domain.repository.LetterRepository
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.GetAvailableLetterTypesUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.ui.create.LetterCreateViewModel
import com.android.feature.letter.ui.detail.LetterDetailViewModel
import com.android.feature.letter.ui.list.LetterListViewModel
import com.android.feature.letter.ui.revise.LetterReviseViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the letter feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * and consumes the shared kernel (current-user + upload/presigned) from :core:common — no compile
 * dependency on :data / :domain / :core:network. The create/revise ViewModels keep their exact
 * constructor graph, including the auth-stripped `named("uploadOkHttpClient")` client for the
 * presigned PUT.
 */
val letterModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LetterApiService::class.java) }

    single<LetterRepository> { LetterRepositoryImpl(apiService = get()) }

    factory { GetAvailableLetterTypesUseCase() }
    factory { CreateLetterUseCase(get()) }
    factory { GetUserLettersUseCase(get()) }
    factory { GetLetterDetailUseCase(get()) }
    factory { GetListrecipientsUseCase(get()) }
    factory { UpdateLetterUseCase(get()) }
    factory { DeleteLetterUseCase(get()) }

    viewModel { LetterListViewModel(get(), get(), get()) }
    viewModel { LetterDetailViewModel(get(), get(), get()) }
    viewModel {
        LetterCreateViewModel(get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient")))
    }
    viewModel {
        LetterReviseViewModel(get(), get(), get(), get(), get(named("uploadOkHttpClient")))
    }
}
