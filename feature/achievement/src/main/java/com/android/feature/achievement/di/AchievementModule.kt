package com.android.feature.achievement.di

import com.android.feature.achievement.data.remote.AchievementApiService
import com.android.feature.achievement.data.repository.AchievementRepositoryImpl
import com.android.feature.achievement.domain.repository.AchievementRepository
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.DeleteAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementsUseCase
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
import com.android.feature.achievement.domain.usecase.VerifyAchievementUseCase
import com.android.feature.achievement.ui.create.AchievementCreateViewModel
import com.android.feature.achievement.ui.detail.AchievementDetailViewModel
import com.android.feature.achievement.ui.list.AchievementListViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val achievementModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AchievementApiService::class.java) }

    single<AchievementRepository> { AchievementRepositoryImpl(apiService = get()) }

    factory { GetMyAchievementsUseCase(get()) }
    factory { GetAchievementsUseCase(get()) }
    factory { GetAchievementDetailUseCase(get()) }
    factory { VerifyAchievementUseCase(get()) }
    factory { DeleteAchievementUseCase(get()) }
    factory { CreateAchievementUseCase(get()) }
    factory { UpdateAchievementUseCase(get()) }
    factory { GetTeamMemberCandidatesUseCase(get()) }

    viewModel { AchievementListViewModel(get(), get(), get()) }
    viewModel { AchievementDetailViewModel(get(), get(), get(), get(), get()) }
    viewModel {
        AchievementCreateViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient"))
        )
    }
}
