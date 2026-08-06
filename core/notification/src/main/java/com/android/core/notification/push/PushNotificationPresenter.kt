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
import com.android.core.notification.R
import com.android.core.notification.domain.model.PushMessage

/**
 * Draws a push that arrived while the app was in the foreground.
 *
 * Only that case: when the app is backgrounded or dead the FCM SDK renders the `notification` block
 * itself and never calls into this process, so posting here as well would show the user two.
 */
class PushNotificationPresenter(
    private val context: Context,
) {

    @SuppressLint("MissingPermission") // guarded by canPost() below
    fun show(message: PushMessage) {
        if (!canPost()) {
            Log.d(TAG, "Notifications not permitted, dropping foreground push")
            return
        }
        PushNotificationChannel.ensure(context)

        // Resolved through the package manager rather than by naming MainActivity: this module sits
        // under :core and must not reach into :app. The launcher activity is `singleTask`, so a tap
        // while the app is alive is delivered to its onNewIntent instead of starting a second one.
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.let { PushPayload.writeTo(it, message) }
            ?: return

        // One request code per notification row, so two pushes never share (and overwrite) each
        // other's extras through FLAG_UPDATE_CURRENT.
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
