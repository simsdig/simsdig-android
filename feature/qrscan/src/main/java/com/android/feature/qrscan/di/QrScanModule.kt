package com.android.feature.qrscan.di

import com.android.feature.qrscan.data.remote.QrScanApiService
import com.android.feature.qrscan.data.repository.QrScanRepositoryImpl
import com.android.feature.qrscan.domain.repository.QrScanRepository
import com.android.feature.qrscan.domain.usecase.ScanQrUseCase
import com.android.feature.qrscan.ui.scanner.QrScannerViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

val qrScanModule = module {
    // Reuse the shared Retrofit (built in :core:network) via the named qualifier.
    single { get<Retrofit>(qualifier = named("retrofit")).create(QrScanApiService::class.java) }

    single<QrScanRepository> { QrScanRepositoryImpl(apiService = get()) }

    factory { ScanQrUseCase(get()) }

    viewModel { QrScannerViewModel(get()) }
}
