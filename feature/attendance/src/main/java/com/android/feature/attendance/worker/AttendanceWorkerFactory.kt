package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.util.AttendancePhotoFileStore
import okhttp3.OkHttpClient
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named

/**
 * Resolves [AttendancePunchWorker]'s dependencies from Koin — this app has no Hilt/WorkManager
 * DI extension, so `CoreApplication` hands this to `Configuration.Provider` directly.
 */
class AttendanceWorkerFactory : WorkerFactory(), KoinComponent {

    private val queueStore: AttendanceOfflineQueueStore by inject()
    private val attendanceRepository: AttendanceRepository by inject()
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase by inject()
    private val photoFileStore: AttendancePhotoFileStore by inject()
    private val evidenceStore: AttendanceEvidenceStore by inject()
    private val failedPunchStore: AttendanceFailedPunchStore by inject()
    private val notifier: AttendancePunchNotifier by inject()
    private val uploadOkHttpClient: OkHttpClient by inject(named("uploadOkHttpClient"))

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            AttendancePunchWorker::class.java.name -> AttendancePunchWorker(
                appContext,
                workerParameters,
                queueStore,
                attendanceRepository,
                createPresignedUrlUseCase,
                photoFileStore,
                evidenceStore,
                failedPunchStore,
                notifier,
                uploadOkHttpClient
            )
            else -> null
        }
    }
}
