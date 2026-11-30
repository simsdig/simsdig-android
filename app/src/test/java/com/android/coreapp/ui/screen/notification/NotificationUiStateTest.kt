package com.android.coreapp.ui.screen.notification

import com.android.coreapp.appNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `isEmpty` is a three-way agreement, not a list check: the empty state is only honest when there
 * is nothing to show, nothing on the way, and nothing to explain. Any one of the three failing has
 * its own thing to render — a spinner, a row, or a message — and showing "belum ada notifikasi"
 * over any of them would be a lie.
 */
class NotificationUiStateTest {

    @Test
    fun `nothing loaded, nothing loading and nothing wrong is the empty state`() {
        val state = NotificationUiState()

        assertTrue(state.isEmpty)
    }

    @Test
    fun `a row on the list is not empty`() {
        val state = NotificationUiState(notifications = listOf(appNotification()))

        assertFalse(state.isEmpty)
    }

    @Test
    fun `a first load in flight is not empty — the spinner has the screen`() {
        val state = NotificationUiState(isLoading = true)

        assertFalse(state.isEmpty)
    }

    @Test
    fun `a failure is not empty — the message has the screen`() {
        val state = NotificationUiState(error = "Masalah koneksi internet")

        assertFalse(state.isEmpty)
    }

    /** `isLoadingMore` is deliberately not part of it: page two loads *under* an existing list. */
    @Test
    fun `a later page in flight does not change the verdict`() {
        assertTrue(NotificationUiState(isLoadingMore = true).isEmpty)
        assertFalse(
            NotificationUiState(
                notifications = listOf(appNotification()),
                isLoadingMore = true,
            ).isEmpty,
        )
    }

    @Test
    fun `the badge and the paging flags start at nothing`() {
        val state = NotificationUiState()

        assertEquals(0, state.unreadCount)
        assertFalse(state.isLoading)
        assertFalse(state.isLoadingMore)
        assertFalse(state.isEndReached)
        assertNull(state.error)
        assertTrue(state.notifications.isEmpty())
    }

    @Test
    fun `either page in flight makes the list busy`() {
        assertFalse(NotificationUiState().isBusy)
        assertTrue(NotificationUiState(isLoading = true).isBusy)
        assertTrue(NotificationUiState(isLoadingMore = true).isBusy)
    }
}
