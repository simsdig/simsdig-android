package com.android.core.common.oauth

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Carries the callback link from the Activity that received the Intent to whoever is waiting to
 * exchange the code, mirroring [com.android.core.notification.push.PushNavigationEvent].
 *
 * A [Channel] rather than a SharedFlow for the same reason it uses one: the browser can hand the
 * link back after Android has killed the app, so the Intent arrives before any collector exists. A
 * channel holds it until someone collects, and hands it over exactly once, so a rotation does not
 * replay a code that has already been spent — and a one-time code that is spent twice is refused
 * by the server anyway.
 *
 * What travels here is the raw URL, unparsed and untrusted. Any app or web page can send the device
 * to this https link, so it means nothing until [OAuthAuthorization.parseCallback] has matched it
 * against the `state` this device sent.
 */
object OAuthCallbackEvent : OAuthCallbackSource {

    private val _links = Channel<String>(Channel.BUFFERED)

    override val links: Flow<String> = _links.receiveAsFlow()

    fun emit(url: String) {
        _links.trySend(url)
    }
}

/**
 * The reading half, as whoever waits for the browser sees it.
 *
 * Injected rather than read off the object directly, for the reason a channel has: a collector that
 * is never cancelled stays queued on it. Two screens — or two instances of one — sharing a
 * process-wide channel would take turns receiving, and the one that gets the link might not be the
 * one that started the sign-in.
 */
interface OAuthCallbackSource {
    val links: Flow<String>
}
