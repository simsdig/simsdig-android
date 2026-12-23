package com.android.core.assessment.di

import com.android.core.assessment.integrity.PlayIntegrityProvider
import com.android.core.assessment.location.LocationService
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val assessmentModule = module {
    single { LocationService(androidContext()) }
    single { PlayIntegrityProvider(androidContext()) }
}
