package com.android.core.common.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ServerClockTest {

    private var elapsed = 50_000L
    private var wall = DEVICE_TIME
    private val clock = ServerClock(elapsedRealtime = { elapsed }, wallClock = { wall })

    @Test
    fun `before any server time it reads the device clock`() {
        assertEquals(Instant.ofEpochMilli(DEVICE_TIME), clock.now())
    }

    @Test
    fun `a device clock ten minutes fast is ignored once the server has answered`() {
        wall = SERVER_TIME + 10 * 60_000L

        clock.onServerTime(SERVER_TIME)

        assertEquals(Instant.ofEpochMilli(SERVER_TIME), clock.now())
    }

    @Test
    fun `server time moves forward on the monotonic clock, not the device clock`() {
        clock.onServerTime(SERVER_TIME)

        elapsed += 90_000L
        wall -= 3_600_000L

        assertEquals(Instant.ofEpochMilli(SERVER_TIME + 90_000L), clock.now())
    }

    @Test
    fun `a later Date header within the second it is truncated to does not move the clock back`() {
        clock.onServerTime(SERVER_TIME)
        elapsed += 1_500L

        clock.onServerTime(SERVER_TIME + 1_000L)

        assertEquals(Instant.ofEpochMilli(SERVER_TIME + 1_500L), clock.now())
    }

    @Test
    fun `a server time far from the running one takes over`() {
        clock.onServerTime(SERVER_TIME)
        elapsed += 1_000L

        clock.onServerTime(SERVER_TIME + 60_000L)

        assertEquals(Instant.ofEpochMilli(SERVER_TIME + 60_000L), clock.now())
    }

    private companion object {
        const val SERVER_TIME = 1_793_000_000_000L
        const val DEVICE_TIME = 1_793_000_123_000L
    }
}
