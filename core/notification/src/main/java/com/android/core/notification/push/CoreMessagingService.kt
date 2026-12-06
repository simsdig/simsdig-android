package com.android.core.notification.push

import android.util.Log
import com.android.core.common.push.PushTokenLifecycle
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.inject

/**
 * Receives a rotated token and foreground messages. Background and cold-start deliveries never reach here:
 * the SDK draws the notification and the tap arrives as a launcher Intent ([PushPayload.fromIntent]).
 */
class CoreMessagingService : FirebaseMessagingService() {

    private val pushTokenLifecycle: PushTokenLifecycle by inject()
    private val presenter: PushNotificationPresenter by inject()

    /**
     * A rotation replaces the session's row server-side, so re-registering is enough.
     * [runBlocking] is deliberate: the service may be torn down on return, so a fire-and-forget launch would race the POST.
     * Kept over its replacement onRegistered, which hands over a Firebase installation ID that Core cannot send to (SG-637).
     */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        Log.d(TAG, "FCM token rotated")
        runBlocking { pushTokenLifecycle.onSignedIn() }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val push = PushPayload.fromData(message.data)
        if (push == null) {
            Log.d(TAG, "Ignoring message with no Core payload")
            return
        }
        presenter.show(push)

        PushInboxEvent.emit()
    }

    private companion object {
        const val TAG = "CoreMessagingService"
    }
}
