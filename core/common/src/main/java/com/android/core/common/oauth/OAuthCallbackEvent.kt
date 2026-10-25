package com.android.core.common.oauth

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

object OAuthCallbackEvent : OAuthCallbackSource {

    private val _links = Channel<String>(Channel.BUFFERED)

    override val links: Flow<String> = _links.receiveAsFlow()

    fun emit(url: String) {
        _links.trySend(url)
    }
}

/** Injected rather than read off the object: a never-cancelled collector stays queued on the channel and could steal the link. */
interface OAuthCallbackSource {
    val links: Flow<String>
}
