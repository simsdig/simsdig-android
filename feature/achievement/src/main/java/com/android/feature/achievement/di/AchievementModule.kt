package com.android.feature.achievement.di

import com.android.feature.achievement.data.remote.AchievementApiService
import com.android.feature.achievement.data.repository.AchievementRepositoryImpl
import com.android.feature.achievement.domain.repository.AchievementRepository
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
import com.android.feature.achievement.ui.create.AchievementCreateViewModel
import com.android.feature.achievement.ui.detail.AchievementDetailViewModel
import com.android.feature.achievement.ui.list.AchievementListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Koin wiring for the achievement feature. Aggregated by :app in
 * [com.android.coreapp.CoreApplication].
 *
 * Reuses the shared Retrofit built by :core:network via the runtime qualifier `named("retrofit")`,
 * and consumes the shared kernel (current-user + upload/presigned) from :core:common — no compile
 * dependency on :data / :domain / :core:network. The create ViewModel keeps its exact constructor
 * graph, including the auth-stripped `named("uploadOkHttpClient")` client for the presigned PUT.
 */
val achievementModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AchievementApiService::class.java) }

    single<AchievementRepository> { AchievementRepositoryImpl(apiService = get()) }

    factory { GetMyAchievementsUseCase(get()) }
    factory { GetAchievementDetailUseCase(get()) }
    factory { CreateAchievementUseCase(get()) }
    factory { UpdateAchievementUseCase(get()) }
    factory { GetTeamMemberCandidatesUseCase(get()) }

    viewModel { AchievementListViewModel(get()) }
    viewModel { AchievementDetailViewModel(get(), get(), get()) }
    viewModel {
        AchievementCreateViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient"))
        )
    }
}
