package com.android.core.notification.di

import com.android.core.common.push.PushTokenLifecycle
import com.android.core.notification.data.remote.DeviceTokenApiService
import com.android.core.notification.data.remote.NotificationInboxApiService
import com.android.core.notification.data.repository.DeviceTokenRepositoryImpl
import com.android.core.notification.data.repository.NotificationInboxRepositoryImpl
import com.android.core.notification.domain.repository.DeviceTokenRepository
import com.android.core.notification.domain.repository.NotificationInboxRepository
import com.android.core.notification.domain.usecase.ClearNotificationsUseCase
import com.android.core.notification.domain.usecase.DeleteNotificationUseCase
import com.android.core.notification.domain.usecase.GetNotificationsUseCase
import com.android.core.notification.domain.usecase.MarkAllNotificationsReadUseCase
import com.android.core.notification.domain.usecase.MarkNotificationReadUseCase
import com.android.core.notification.push.FcmPushTokenLifecycle
import com.android.core.notification.push.PushNotificationPresenter
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Push wiring (AND-97). [DeviceTokenApiService] reuses the Retrofit built by :core:network via the
 * runtime qualifier `named("retrofit")`, so the token calls carry the same Bearer and the same
 * per-school host rewrite as every other request.
 *
 * This module is the only place [PushTokenLifecycle] is bound; :core:common declares the interface
 * and calls it, but ships no implementation, so nothing here can be resolved unless :app loads this.
 */
val notificationModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(DeviceTokenApiService::class.java) }
    single<DeviceTokenRepository> { DeviceTokenRepositoryImpl(apiService = get()) }

    // Inbox (the bell) — same Retrofit, same Bearer, same host rewrite as the device half.
    single { get<Retrofit>(qualifier = named("retrofit")).create(NotificationInboxApiService::class.java) }
    single<NotificationInboxRepository> { NotificationInboxRepositoryImpl(apiService = get()) }
    factory { GetNotificationsUseCase(repository = get()) }
    factory { MarkNotificationReadUseCase(repository = get()) }
    factory { MarkAllNotificationsReadUseCase(repository = get()) }
    factory { DeleteNotificationUseCase(repository = get()) }
    factory { ClearNotificationsUseCase(repository = get()) }

    single<PushTokenLifecycle> {
        FcmPushTokenLifecycle(sessionRepository = get(), deviceTokenRepository = get())
    }
    single { PushNotificationPresenter(context = androidContext()) }
}
