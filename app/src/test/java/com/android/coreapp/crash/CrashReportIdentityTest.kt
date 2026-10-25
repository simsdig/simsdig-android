package com.android.coreapp.crash

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportIdentityTest {

    private class RecordingKeys : CrashReportKeys {
        val sent = mutableListOf<Pair<String, String>>()
        private var userId = ""

        override fun setUserId(id: String) {
            userId = id
        }

        override fun setSchool(host: String) {
            sent += userId to host
        }
    }

    private val userId = MutableStateFlow<String?>(null)
    private val baseUrl = MutableStateFlow<String?>(SCHOOL_URL)
    private val keys = RecordingKeys()

    private fun kotlinx.coroutines.test.TestScope.startFollowing() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            CrashReportIdentity(userId, baseUrl, keys).follow()
        }
        runCurrent()
    }

    @Test
    fun `a signed-in account tags reports with its id and the school host`() = runTest {
        userId.value = USER_ID
        startFollowing()

        assertEquals(listOf(USER_ID to SCHOOL_HOST), keys.sent)
    }

    @Test
    fun `signing out clears both keys although the school stays selected`() = runTest {
        userId.value = USER_ID
        startFollowing()

        userId.value = null
        runCurrent()

        assertEquals(listOf(USER_ID to SCHOOL_HOST, "" to ""), keys.sent)
    }

    @Test
    fun `no account sends blank keys, never the school alone`() = runTest {
        startFollowing()

        assertEquals(listOf("" to ""), keys.sent)
    }

    @Test
    fun `switching to another school re-tags the account`() = runTest {
        userId.value = USER_ID
        startFollowing()

        baseUrl.value = "https://sims.sman2samarinda.sch.id/"
        runCurrent()

        assertEquals(listOf(USER_ID to SCHOOL_HOST, USER_ID to "sims.sman2samarinda.sch.id"), keys.sent)
    }

    @Test
    fun `the school is cut to its host, and an unreadable base URL sends none`() {
        assertEquals(SCHOOL_HOST, schoolHost("https://sims.sman1samarinda.sch.id/api/v1?q=name"))
        assertEquals("", schoolHost("not a url"))
        assertEquals("", schoolHost(null))
    }

    private companion object {
        const val USER_ID = "user-7f3a"
        const val SCHOOL_URL = "https://sims.sman1samarinda.sch.id/"
        const val SCHOOL_HOST = "sims.sman1samarinda.sch.id"
    }
}
