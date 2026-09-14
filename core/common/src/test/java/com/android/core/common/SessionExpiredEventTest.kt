package com.android.core.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * The event is raised from OkHttp's thread with `tryEmit`, which cannot suspend, while the
 * navigation graph is always collecting. Those two facts together are what the buffer is for.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionExpiredEventTest {

    @Test
    fun `an emit reaches a collector that is already listening`() = runTest {
        var received = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            SessionExpiredEvent.sessionExpired.collect { received++ }
        }

        SessionExpiredEvent.emit()

        assertEquals(1, received)
    }

    /**
     * The shape the event had until SG-4, pinned so nobody "simplifies" the buffer away again: with
     * a collector attached, an unbuffered shared flow refuses every `tryEmit`.
     */
    @Test
    fun `an unbuffered shared flow drops the event once someone is collecting`() = runTest {
        val unbuffered = MutableSharedFlow<Unit>(replay = 0)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            unbuffered.collect { }
        }

        assertFalse(unbuffered.tryEmit(Unit))
    }

    /**
     * Five requests failing at once raise this five times from five OkHttp threads, before the
     * collector on the main thread has had a turn. One slot with drop-oldest turns that into one
     * navigation instead of five stacked trips to the same screen.
     *
     * `runCurrent`, not `advanceUntilIdle`, on both sides: the collector lives in `backgroundScope`,
     * whose coroutines `advanceUntilIdle` deliberately leaves unprocessed once nothing else is left.
     */
    @Test
    fun `a burst of refusals is one trip to the picker, not several`() = runTest {
        var received = 0
        backgroundScope.launch {
            SessionExpiredEvent.sessionExpired.collect { received++ }
        }
        runCurrent() // subscribed, and now waiting for the scheduler like a main thread would

        SessionExpiredEvent.emit()
        SessionExpiredEvent.emit()
        SessionExpiredEvent.emit()
        runCurrent()

        assertEquals(1, received)
    }
}
