package com.android.coreapp.crash

import com.android.core.common.session.SessionIdentity
import com.android.coreapp.CRASH_SCHOOL_HOST
import com.android.coreapp.CRASH_SCHOOL_URL
import com.android.coreapp.CRASH_USER_ID
import com.android.coreapp.RecordingCrashReportKeys
import com.android.coreapp.RecordingCrashReportKeys.Sent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportIdentityTest {

    private val identity = MutableStateFlow(SessionIdentity(userId = null, schoolBaseUrl = CRASH_SCHOOL_URL))
    private val keys = RecordingCrashReportKeys()

    private fun TestScope.startFollowing() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            CrashReportIdentity(identity, keys).follow()
        }
        runCurrent()
    }

    private fun signIn() {
        identity.value = identity.value.copy(userId = CRASH_USER_ID)
    }

    @Test
    fun `a signed-in account tags reports with its id and the school host`() = runTest {
        signIn()
        startFollowing()

        assertEquals(listOf(Sent.UserId(CRASH_USER_ID), Sent.School(CRASH_SCHOOL_HOST)), keys.sent)
    }

    @Test
    fun `signing out clears both keys although the school stays selected`() = runTest {
        signIn()
        startFollowing()
        keys.sent.clear()

        identity.value = identity.value.copy(userId = null)
        runCurrent()

        assertEquals(listOf(Sent.UserId(""), Sent.School("")), keys.sent)
    }

    @Test
    fun `no account sends blank keys, never the school alone`() = runTest {
        startFollowing()

        assertEquals(listOf(Sent.UserId(""), Sent.School("")), keys.sent)
    }

    @Test
    fun `switching to another school re-tags the account`() = runTest {
        signIn()
        startFollowing()
        keys.sent.clear()

        identity.value = identity.value.copy(schoolBaseUrl = "https://sims.sman2samarinda.sch.id/")
        runCurrent()

        assertEquals(listOf(Sent.UserId(CRASH_USER_ID), Sent.School("sims.sman2samarinda.sch.id")), keys.sent)
    }

    @Test
    fun `a change that leaves the tags as they are sends nothing`() = runTest {
        signIn()
        startFollowing()
        keys.sent.clear()

        identity.value = identity.value.copy(schoolBaseUrl = "$CRASH_SCHOOL_URL/api")
        runCurrent()

        assertEquals(emptyList<Sent>(), keys.sent)
    }
}
