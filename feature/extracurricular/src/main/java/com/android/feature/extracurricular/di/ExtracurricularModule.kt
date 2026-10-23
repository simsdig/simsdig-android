package com.android.feature.extracurricular.di

import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.data.repository.ExtracurricularRepositoryImpl
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import com.android.feature.extracurricular.domain.usecase.AddExternalMemberUseCase
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularDetailUseCase
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularsUseCase
import com.android.feature.extracurricular.domain.usecase.GetManagedClubUseCase
import com.android.feature.extracurricular.domain.usecase.GetMembershipStatusUseCase
import com.android.feature.extracurricular.domain.usecase.GetMyMembershipsUseCase
import com.android.feature.extracurricular.domain.usecase.JoinExtracurricularUseCase
import com.android.feature.extracurricular.domain.usecase.RemoveMemberUseCase
import com.android.feature.extracurricular.domain.usecase.ReviewMemberUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateClubUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateMemberRoleUseCase
import com.android.feature.extracurricular.domain.usecase.UploadExtracurricularImageUseCase
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailViewModel
import com.android.feature.extracurricular.ui.list.ExtracurricularListViewModel
import com.android.feature.extracurricular.ui.manage.ExtracurricularManageViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val extracurricularModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(ExtracurricularApiService::class.java) }

    single<ExtracurricularRepository> {
        ExtracurricularRepositoryImpl(apiService = get(), sessionRepository = get())
    }

    single { ExtracurricularJoinPreferences(dataStore = get()) }

    factory { GetExtracurricularsUseCase(get()) }
    factory { GetExtracurricularDetailUseCase(get()) }
    factory { JoinExtracurricularUseCase(get()) }
    factory { GetMembershipStatusUseCase(get()) }
    factory { GetMyMembershipsUseCase(get()) }

    factory { GetManagedClubUseCase(get()) }
    factory { ReviewMemberUseCase(get()) }
    factory { UpdateMemberRoleUseCase(get()) }
    factory { RemoveMemberUseCase(get()) }
    factory { AddExternalMemberUseCase(get()) }
    factory { UpdateClubUseCase(get()) }
    factory {
        UploadExtracurricularImageUseCase(
            createPresignedUrl = get(),
            uploadClient = get(named("uploadOkHttpClient")),
        )
    }

    viewModel { ExtracurricularListViewModel(get(), get(), get(), get()) }
    viewModel { ExtracurricularDetailViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { ExtracurricularManageViewModel(get(), get(), get(), get(), get(), get(), get()) }
}
