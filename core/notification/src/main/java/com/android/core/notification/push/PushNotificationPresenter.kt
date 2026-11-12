package com.android.core.notification.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.android.core.common.assessment.AssessmentSession
import com.android.core.notification.R
import com.android.core.notification.domain.model.PushMessage

/** Draws a push that arrived in the foreground only: otherwise the FCM SDK renders the `notification` block itself, and posting here would show two. */
class PushNotificationPresenter(
    private val context: Context,
) {

    @SuppressLint("MissingPermission") // guarded by canPost() below
    fun show(message: PushMessage) {
        // A heads-up over an exam is both a distraction and, once tapped, a way out of the runner (SG-479).
        // The row is still in the inbox, which the caller refreshes either way.
        if (AssessmentSession.isActive) {
            Log.d(TAG, "Assessment in progress, not drawing foreground push")
            return
        }
        if (!canPost()) {
            Log.d(TAG, "Notifications not permitted, dropping foreground push")
            return
        }
        PushNotificationChannel.ensure(context)

        // Resolved through the package manager: this module sits under :core and must not reach into :app.
        // The launcher activity is `singleTask`, so a tap while alive goes to onNewIntent.
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.let { PushPayload.writeTo(it, message) }
            ?: return

        // One request code per row, so two pushes never overwrite each other's extras through FLAG_UPDATE_CURRENT.
        val requestCode = message.notificationId.ifBlank { message.entityId }.hashCode()
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, PushNotificationChannel.ID)
            .setSmallIcon(R.drawable.ic_core_push)
            .setColor(ContextCompat.getColor(context, R.color.core_push_accent))
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(requestCode, notification) }
            .onFailure { Log.w(TAG, "Failed to post notification", it) }
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private companion object {
        const val TAG = "PushPresenter"
    }
}
