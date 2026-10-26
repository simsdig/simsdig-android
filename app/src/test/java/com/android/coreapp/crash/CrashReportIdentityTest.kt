package com.android.coreapp.crash

import com.android.core.common.session.SessionIdentity
import com.android.coreapp.CRASH_SCHOOL_HOST
import com.android.coreapp.CRASH_SCHOOL_URL
import com.android.coreapp.CRASH_USER_ID
import com.android.coreapp.RecordingCrashReportKeys
import com.android.coreapp.RecordingCrashReportKeys.Sent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportIdentityTest {

    private val identity = MutableStateFlow(SessionIdentity(userId = null, schoolBaseUrl = CRASH_SCHOOL_URL))
    private val keys = RecordingCrashReportKeys()

    private fun TestScope.startFollowing(source: Flow<SessionIdentity> = identity) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            CrashReportIdentity(source, keys).follow()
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

    @Test
    fun `a failed read clears the tags, then follows the store again`() = runTest {
        var reads = 0
        val failsOnce = flow {
            reads++
            if (reads == 1) {
                emit(SessionIdentity(userId = CRASH_USER_ID, schoolBaseUrl = CRASH_SCHOOL_URL))
                throw IOException("store unreadable")
            }
            identity.collect { emit(it) }
        }
        startFollowing(failsOnce)

        assertEquals(
            listOf(Sent.UserId(CRASH_USER_ID), Sent.School(CRASH_SCHOOL_HOST), Sent.UserId(""), Sent.School("")),
            keys.sent
        )
        keys.sent.clear()

        signIn()
        advanceTimeBy(CrashReportIdentity.RETRY_DELAY_MS)
        runCurrent()

        assertEquals(listOf(Sent.UserId(CRASH_USER_ID), Sent.School(CRASH_SCHOOL_HOST)), keys.sent)
    }

    @Test
    fun `a store that keeps failing is read again less and less often, up to every five minutes`() {
        val waits = (0L..8L).map { CrashReportIdentity.retryDelayMs(it) / 1_000 }

        assertEquals(listOf(5L, 10L, 20L, 40L, 80L, 160L, 300L, 300L, 300L), waits)
        assertEquals(CrashReportIdentity.MAX_RETRY_DELAY_MS, CrashReportIdentity.retryDelayMs(Long.MAX_VALUE))
    }
}
