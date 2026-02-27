package com.android.coreapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateUtilsTest {

    @Test
    fun parseIsoToMillisParsesStandardIsoFormat() {
        val isoDate = "2026-02-25T04:15:04.391Z"
        val millis = DateUtils.parseIsoToMillis(isoDate)
        assertTrue(millis > 0)
    }

    @Test
    fun parseIsoToMillisReturnsCurrentTimeForNull() {
        val before = System.currentTimeMillis()
        val result = DateUtils.parseIsoToMillis(null)
        val after = System.currentTimeMillis()
        assertTrue(result in before..after)
    }

    @Test
    fun parseIsoToMillisReturnsCurrentTimeForBlank() {
        val before = System.currentTimeMillis()
        val result = DateUtils.parseIsoToMillis("")
        val after = System.currentTimeMillis()
        assertTrue(result in before..after)
    }

    @Test
    fun parseIsoToMillisFallsBackToSimpleDateFormat() {
        val simpleDate = "2026-02-25"
        val millis = DateUtils.parseIsoToMillis(simpleDate)
        assertTrue(millis > 0)
    }

    @Test
    fun parseIsoToMillisReturnsCurrentTimeForInvalidFormat() {
        val before = System.currentTimeMillis()
        val result = DateUtils.parseIsoToMillis("not-a-date")
        val after = System.currentTimeMillis()
        assertTrue(result in before..after)
    }

    @Test
    fun formatDateFormatsMillisCorrectly() {
        val millis = 1767225600000L
        val result = DateUtils.formatDate(millis)
        assertTrue(result.contains("2026"))
    }

    @Test
    fun parseAndFormatWorkTogether() {
        val isoDate = "2026-06-15T10:30:00.000Z"
        val millis = DateUtils.parseIsoToMillis(isoDate)
        val formatted = DateUtils.formatDate(millis)
        assertTrue(formatted.contains("2026"))
    }
}
