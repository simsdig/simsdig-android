package com.android.feature.attendance.ui.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttendanceQrPayloadTest {

    @Test
    fun `parses sessionId from colon-delimited payload and keeps raw string as payload`() {
        val raw = "session-abc:123456:1700000000"

        val result = parseAttendanceQrPayload(raw)

        assertEquals("session-abc", result?.sessionId)
        assertEquals(raw, result?.payload)
    }

    @Test
    fun `returns null when there is no colon`() {
        assertNull(parseAttendanceQrPayload("not-a-valid-qr"))
    }

    @Test
    fun `returns null when sessionId segment is blank`() {
        assertNull(parseAttendanceQrPayload(":123456:1700000000"))
    }

    @Test
    fun `returns null for empty string`() {
        assertNull(parseAttendanceQrPayload(""))
    }
}
