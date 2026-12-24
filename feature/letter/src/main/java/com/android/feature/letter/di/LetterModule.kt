package com.android.feature.letter.di

import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.OutgoingLetterApiService
import com.android.feature.letter.data.repository.LetterRepositoryImpl
import com.android.feature.letter.data.repository.OutgoingLetterRepositoryImpl
import com.android.feature.letter.domain.repository.LetterRepository
import com.android.feature.letter.domain.repository.OutgoingLetterRepository
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.DecideLetterRequestUseCase
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetRequestTypesUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.ui.create.LetterCreateViewModel
import com.android.feature.letter.ui.detail.LetterDetailViewModel
import com.android.feature.letter.ui.list.LetterListViewModel
import com.android.feature.letter.ui.outgoing.detail.OutgoingLetterDetailViewModel
import com.android.feature.letter.ui.revise.LetterReviseViewModel
import com.android.feature.letter.ui.upload.AttachmentUploader
import com.android.feature.letter.ui.upload.LetterAttachmentUploader
import com.android.feature.letter.ui.upload.LetterFileUploader
import kotlinx.coroutines.Dispatchers
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val letterModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(LetterApiService::class.java) }

    // Letter attachments: presign as LETTER, shrink an image to 2 MiB, refuse a larger PDF.
    factory<AttachmentUploader> {
        LetterAttachmentUploader(
            uploader = LetterFileUploader(get(), get(named("uploadOkHttpClient")), Dispatchers.IO),
            work = Dispatchers.IO,
        )
    }

    single<LetterRepository> { LetterRepositoryImpl(apiService = get()) }

    factory { GetRequestTypesUseCase(get()) }
    factory { CreateLetterUseCase(get()) }
    factory { GetUserLettersUseCase(get()) }
    factory { GetLetterDetailUseCase(get()) }
    factory { GetListrecipientsUseCase(get()) }
    factory { UpdateLetterUseCase(get()) }
    factory { DeleteLetterUseCase(get()) }
    factory { GetLetterApprovalsUseCase(get()) }
    factory { DecideLetterRequestUseCase(get()) }


    single { get<Retrofit>(qualifier = named("retrofit")).create(OutgoingLetterApiService::class.java) }

    single<OutgoingLetterRepository> { OutgoingLetterRepositoryImpl(apiService = get()) }

    factory { GetOutgoingRolesUseCase(get()) }
    factory { GetOutgoingLetterUseCase(get()) }
    factory { GetSharedDocumentsUseCase(get()) }

    viewModel { LetterListViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { LetterDetailViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { LetterCreateViewModel(get(), get(), get(), get(), get()) }
    viewModel { LetterReviseViewModel(get(), get(), get(), get(), get()) }

    viewModel { OutgoingLetterDetailViewModel(get(), get()) }
}
