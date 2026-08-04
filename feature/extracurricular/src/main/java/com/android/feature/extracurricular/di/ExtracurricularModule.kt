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
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(ExtracurricularApiService::class.java) }

    // sessionRepository (:core:common) decides which of the two server projections answers a
    // reader, since only one of them says who advises a club.
    single<ExtracurricularRepository> {
        ExtracurricularRepositoryImpl(apiService = get(), sessionRepository = get())
    }

    // Reuse the shared DataStore<Preferences> (built in :core:common dataStoreModule).
    single { ExtracurricularJoinPreferences(dataStore = get()) }

    factory { GetExtracurricularsUseCase(get()) }
    factory { GetExtracurricularDetailUseCase(get()) }
    factory { JoinExtracurricularUseCase(get()) }
    factory { GetMembershipStatusUseCase(get()) }
    factory { GetMyMembershipsUseCase(get()) }

    // Advisor writes
    factory { GetManagedClubUseCase(get()) }
    factory { ReviewMemberUseCase(get()) }
    factory { UpdateMemberRoleUseCase(get()) }
    factory { RemoveMemberUseCase(get()) }
    factory { AddExternalMemberUseCase(get()) }
    factory { UpdateClubUseCase(get()) }
    // The auth-stripped client (:core:network): a presigned PUT is signed by its URL, and sending
    // the session bearer alongside it makes S3 reject the request.
    factory {
        UploadExtracurricularImageUseCase(
            createPresignedUrl = get(),
            uploadClient = get(named("uploadOkHttpClient")),
        )
    }

    // Args: getExtracurriculars, getMyMemberships, joinPreferences, getCurrentUser (from
    // :core:common userModule)
    viewModel { ExtracurricularListViewModel(get(), get(), get(), get()) }
    // Args: getDetail, join, getMembershipStatus, getCurrentUser (from :core:common
    // userModule), joinPreferences, sessionRepository (:core:common, for the permission gate)
    viewModel { ExtracurricularDetailViewModel(get(), get(), get(), get(), get(), get()) }
    // Args: getManagedClub, reviewMember, updateMemberRole, removeMember, addExternalMember,
    // updateClub, uploadImage
    viewModel { ExtracurricularManageViewModel(get(), get(), get(), get(), get(), get(), get()) }
}
