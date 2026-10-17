package com.android.core.assessment.integrity

import android.app.ActivityManager
import org.junit.Assert.assertEquals
import org.junit.Test

/** What `ActivityManager.getLockTaskModeState()` granted, read back rather than assumed (AND-59). */
class LockTaskTierTest {

    @Test
    fun `device-owner lock task is the full lock`() {
        assertEquals(LockTaskTier.LOCKED, lockTaskTierOf(ActivityManager.LOCK_TASK_MODE_LOCKED))
    }

    @Test
    fun `screen pinning is the pinned tier`() {
        assertEquals(LockTaskTier.PINNED, lockTaskTierOf(ActivityManager.LOCK_TASK_MODE_PINNED))
    }

    @Test
    fun `no lock task, or a mode this build does not know, is none`() {
        assertEquals(LockTaskTier.NONE, lockTaskTierOf(ActivityManager.LOCK_TASK_MODE_NONE))
        assertEquals(LockTaskTier.NONE, lockTaskTierOf(99))
    }
}
