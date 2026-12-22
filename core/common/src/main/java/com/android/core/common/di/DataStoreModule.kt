package com.android.core.common.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.android.core.common.device.DevicePreferences
import com.android.core.common.session.AuthPreferences
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_preferences")

val dataStoreModule = module {
    single { androidContext().dataStore }
    single { AuthPreferences(get()) }
    single { DevicePreferences(dataStore = get()) }
}
