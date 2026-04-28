package com.android.coreapp

import android.app.Application
import com.android.coreapp.di.useCaseModule
import com.android.coreapp.di.viewModelModule
import com.android.data.di.dataStoreModule
import com.android.data.di.networkModule
import com.android.data.di.repositoryModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class CoreApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@CoreApplication)
            modules(
                listOf(
                    dataStoreModule,
                    networkModule,
                    repositoryModule,
                    useCaseModule,
                    viewModelModule
                )
            )
        }
    }
}
