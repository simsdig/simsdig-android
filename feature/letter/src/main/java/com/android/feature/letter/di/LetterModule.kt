package com.android.feature.letter.di

import com.android.feature.letter.data.remote.DispositionApiService
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.OutgoingLetterApiService
import com.android.feature.letter.data.repository.DispositionRepositoryImpl
import com.android.feature.letter.data.repository.LetterRepositoryImpl
import com.android.feature.letter.data.repository.OutgoingLetterRepositoryImpl
import com.android.feature.letter.domain.repository.DispositionRepository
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
import com.android.feature.letter.domain.usecase.disposition.CloseDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.CommentDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.DisposeLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.ForwardDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionRolesUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionsUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetPendingLettersUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.domain.usecase.outgoing.DecideOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingTasksUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.domain.usecase.outgoing.ReviewOutgoingLetterUseCase
import com.android.feature.letter.ui.create.LetterCreateViewModel
import com.android.feature.letter.ui.detail.LetterDetailViewModel
import com.android.feature.letter.ui.disposition.close.DispositionCloseViewModel
import com.android.feature.letter.ui.disposition.detail.DispositionDetailViewModel
import com.android.feature.letter.ui.disposition.dispose.DispositionDisposeViewModel
import com.android.feature.letter.ui.disposition.forward.DispositionForwardViewModel
import com.android.feature.letter.ui.disposition.inbox.DispositionInboxViewModel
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
            uploader = LetterFileUploader(get(), get(named("uploadOkHttpClient")), Dispatchers.IO, "LETTER"),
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

    single { get<Retrofit>(qualifier = named("retrofit")).create(DispositionApiService::class.java) }

    single<DispositionRepository> { DispositionRepositoryImpl(apiService = get()) }

    factory { CloseDispositionUseCase(get()) }
    factory { CommentDispositionUseCase(get()) }
    factory { DisposeLetterUseCase(get()) }
    factory { ForwardDispositionUseCase(get()) }
    factory { GetDispositionRolesUseCase(get()) }
    factory { GetDispositionsUseCase(get()) }
    factory { GetIncomingLetterUseCase(get()) }
    factory { GetLetterDispositionUseCase(get()) }
    factory { GetPendingLettersUseCase(get()) }
    factory { GetRecipientOptionsUseCase(get()) }

    single { get<Retrofit>(qualifier = named("retrofit")).create(OutgoingLetterApiService::class.java) }

    single<OutgoingLetterRepository> { OutgoingLetterRepositoryImpl(apiService = get()) }

    factory { GetOutgoingRolesUseCase(get()) }
    factory { GetOutgoingTasksUseCase(get()) }
    factory { GetOutgoingLetterUseCase(get()) }
    factory { ReviewOutgoingLetterUseCase(get()) }
    factory { DecideOutgoingLetterUseCase(get()) }
    factory { GetSharedDocumentsUseCase(get()) }

    viewModel { LetterListViewModel(get(), get(), get(), get()) }
    viewModel { LetterDetailViewModel(get(), get(), get(), get(), get()) }
    viewModel { LetterCreateViewModel(get(), get(), get(), get(), get()) }
    viewModel { LetterReviseViewModel(get(), get(), get(), get()) }

    viewModel { DispositionInboxViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { OutgoingLetterDetailViewModel(get(), get(), get(), get()) }
    viewModel { DispositionDetailViewModel(get(), get(), get(), get()) }
    viewModel { DispositionDisposeViewModel(get(), get(), get(), get(), get()) }
    viewModel { DispositionForwardViewModel(get(), get(), get(), get()) }
    viewModel {
        DispositionCloseViewModel(get(), get(), get(), get(), get(), get(), get(named("uploadOkHttpClient")))
    }
}
