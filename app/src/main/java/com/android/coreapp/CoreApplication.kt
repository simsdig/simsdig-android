package com.android.coreapp

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.android.coreapp.crash.CrashReportIdentity
import com.android.coreapp.crash.CrashlyticsReportKeys
import com.android.coreapp.di.viewModelModule
import com.android.core.common.session.AuthPreferences
import com.android.feature.attendance.worker.AttendanceWorkerFactory
import com.android.core.assessment.di.assessmentModule
import com.android.core.common.di.dataStoreModule
import com.android.core.common.files.di.filesModule
import com.android.core.common.oauth.di.oauthModule
import com.android.core.common.session.di.sessionModule
import com.android.core.common.schools.di.schoolsModule
import com.android.core.common.settings.di.settingsModule
import com.android.core.common.upload.di.uploadModule
import com.android.core.common.user.di.userModule
import com.android.core.common.user.location.di.locationModule
import com.android.core.network.di.networkModule
import com.android.core.notification.di.notificationModule
import com.android.core.notification.push.PushNotificationChannel
import com.android.feature.achievement.di.achievementModule
import com.android.feature.announcement.di.announcementModule
import com.android.feature.auth.di.authModule
import com.android.feature.attendance.di.attendanceModule
import com.android.feature.calendar.di.calendarModule
import com.android.feature.cbt.di.cbtModule
import com.android.feature.classroster.di.classRosterModule
import com.android.feature.directory.di.directoryModule
import com.android.feature.extracurricular.di.extracurricularModule
import com.android.feature.jadwal.di.jadwalModule
import com.android.feature.letter.di.letterModule
import com.android.feature.lms.di.lmsModule
import com.android.feature.profile.di.profileModule
import com.android.feature.qrscan.di.qrScanModule
import com.android.feature.roombooking.di.roomBookingModule
import com.android.feature.studentcard.di.studentCardModule
import com.android.feature.violation.di.violationModule
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class CoreApplication : Application(), Configuration.Provider {

    // Work the process starts for itself must never end it: an unreadable store or a missing FirebaseApp costs only the tags.
    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e ->
            Log.w(TAG, "Background start-up work failed", e)
        }
    )

    // Read lazily by WorkManager's on-demand init, after Koin has started; the androidx-startup initializer is removed from the manifest.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(GlobalContext.get().get<AttendanceWorkerFactory>())
            .build()

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@CoreApplication)
            modules(
                listOf(
                    dataStoreModule,
                    assessmentModule,
                    uploadModule,
                    filesModule,
                    userModule,
                    locationModule,
                    sessionModule,
                    settingsModule,
                    schoolsModule,
                    oauthModule,
                    networkModule,
                    notificationModule,
                    viewModelModule,
                    authModule,
                    lmsModule,
                    announcementModule,
                    profileModule,
                    achievementModule,
                    letterModule,
                    attendanceModule,
                    extracurricularModule,
                    calendarModule,
                    roomBookingModule,
                    jadwalModule,
                    cbtModule,
                    classRosterModule,
                    directoryModule,
                    qrScanModule,
                    studentCardModule,
                    violationModule
                )
            )
        }

        // Before the first push: a background delivery is drawn by the FCM SDK without entering this process, so the channel must already exist.
        PushNotificationChannel.ensure(this)

        // Follows the stored identity rather than the sign-out use case, so a session that expires on its own is untagged too.
        // Straight from the store, not SessionRepository: every start, a background push or worker included, would otherwise build
        // the TokenStore and the shared OkHttpClient just to read two keys.
        // A debug build collects nothing (the manifest says so), so it keeps no collector alive for keys nobody reads.
        appScope.launch {
            val crashlytics = FirebaseCrashlytics.getInstance()
            if (!crashlytics.isCrashlyticsCollectionEnabled) return@launch
            CrashReportIdentity(
                identity = GlobalContext.get().get<AuthPreferences>().getSessionIdentityFlow(),
                keys = CrashlyticsReportKeys(crashlytics)
            ).follow()
        }
    }

    private companion object {
        const val TAG = "CoreApplication"
    }
}
