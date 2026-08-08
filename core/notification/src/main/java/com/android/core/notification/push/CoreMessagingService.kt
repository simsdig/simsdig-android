package com.android.core.notification.push

import android.util.Log
import com.android.core.common.push.PushTokenLifecycle
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.inject

/**
 * Receives the two things FCM delivers into the app process: a rotated registration token, and a
 * message that arrived while the app was in the foreground.
 *
 * A background or cold-start delivery never reaches here — the SDK draws the `notification` block
 * itself and the tap arrives as a launcher Intent, which [PushPayload.fromIntent] reads instead.
 */
class CoreMessagingService : FirebaseMessagingService() {

    private val pushTokenLifecycle: PushTokenLifecycle by inject()
    private val presenter: PushNotificationPresenter by inject()

    /**
     * A rotation while signed in must **replace** the session's row, not add a second — which is
     * what the plain registration call already does server-side (it deletes on both the token and
     * the session before inserting), so there is nothing special to do beyond re-registering.
     *
     * [runBlocking] is deliberate: this callback already runs off the main thread, and the service
     * may be torn down as soon as it returns, so a fire-and-forget launch would race the POST.
     */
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

        // The row is already in the inbox server-side by the time FCM delivers this, so the bell
        // only needs telling that re-reading is now worthwhile.
        PushInboxEvent.emit()
    }

    private companion object {
        const val TAG = "CoreMessagingService"
    }
}
