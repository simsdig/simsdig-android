package com.android.coreapp.ui.screen.notification

import com.android.core.common.Resource
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.NotificationPage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.push.PushInboxEvent
import com.android.coreapp.NotificationViewModelHarness
import com.android.coreapp.appNotification
import com.android.coreapp.nextPushTap
import com.android.coreapp.notificationPage
import com.android.coreapp.notificationTest
import com.android.coreapp.notifications
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startInbox
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The bell.
 *
 * Every write in here is optimistic — the row changes on screen before the server has agreed — and
 * three of the four roll back. `open()` deliberately does not: the read flag is bookkeeping, the
 * user asked for a screen, and the next refresh puts the dot back, which is the honest outcome.
 *
 * The paging has two edges worth naming. `unreadCount` is never counted from the loaded rows — it
 * rides along with every page, so page two overwrites the badge and any local decrement with it —
 * and `isEndReached` is `incoming.size < PAGE_SIZE`, so an exactly-full last page reports "not
 * ended" and `loadMore()` fetches an empty page to find out.
 *
 * Three `object`s outlive the ViewModel: `PushInboxEvent`, `PushNavigationEvent` and (through
 * `logout`) `SchoolProvider`. Their buffers and collectors survive between test methods in one JVM,
 * so `notificationTest` cancels `viewModelScope` and `resetProcessWideState()` empties the channel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = NotificationViewModelHarness()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetProcessWideState()
        unmockkAll()
    }

    private fun page(
        items: List<AppNotification>,
        unreadCount: Int = items.count { !it.isRead },
    ): Flow<Resource<NotificationPage>> =
        flowOf(Resource.Loading(), Resource.Success(notificationPage(items, unreadCount)))

    private fun failure(message: String): Flow<Resource<NotificationPage>> =
        flowOf(Resource.Loading(), Resource.Error(message))

    private fun answering(answer: (Int) -> Flow<Resource<NotificationPage>>) {
        harness.pageAnswer = answer
    }

    private fun toasts(effects: List<NotificationEffect>) =
        effects.filterIsInstance<NotificationEffect.ShowToast>().map { it.message }

    // ---- the first page ----

    @Test
    fun `the inbox is read from init, twenty rows at a time`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }

        val (vm, _) = startInbox(harness)

        // The limit is always sent: Core defaults every list route to ten (AND-84).
        assertEquals(listOf(1 to 20), harness.pageCalls)
        assertEquals(3, vm.uiState.value.notifications.size)
        assertEquals(3, vm.uiState.value.unreadCount)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `the spinner is up while the first page is in flight`() = harness.notificationTest {
        val gate = CompletableDeferred<Unit>()
        answering {
            flow {
                emit(Resource.Loading())
                gate.await()
                emit(Resource.Success(notificationPage(notifications(3))))
            }
        }

        val (vm, _) = startInbox(harness)
        assertTrue(vm.uiState.value.isLoading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `refresh goes back to page one and drops the previous error`() = harness.notificationTest {
        answering { failure("Gagal memuat notifikasi") }
        val (vm, _) = startInbox(harness)
        assertEquals("Gagal memuat notifikasi", vm.uiState.value.error)

        answering { page(notifications(2)) }
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20, 1 to 20), harness.pageCalls)
        assertNull(vm.uiState.value.error)
        assertEquals(2, vm.uiState.value.notifications.size)
    }

    @Test
    fun `refresh puts the paging cursor back to the start`() = harness.notificationTest {
        answering { p -> page(notifications(20, offset = (p - 1) * 20)) }
        val (vm, _) = startInbox(harness)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1 to 20, 2 to 20), harness.pageCalls)

        vm.refresh()
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()

        // Page two again, not page three: refresh reset `loadedPages`.
        assertEquals(listOf(1 to 20, 2 to 20, 1 to 20, 2 to 20), harness.pageCalls)
    }

    // ---- paging ----

    @Test
    fun `page two is appended to page one, not put in its place`() = harness.notificationTest {
        answering { p ->
            if (p == 1) page(notifications(20)) else page(notifications(5, offset = 20))
        }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(25, vm.uiState.value.notifications.size)
        assertEquals("notif-1", vm.uiState.value.notifications.first().id)
        assertEquals("notif-25", vm.uiState.value.notifications.last().id)
        assertFalse(vm.uiState.value.isLoadingMore)
    }

    /** A new notification between two loads pushes page one's last row onto page two (SG-435). */
    @Test
    fun `a row repeated by the next page is kept once`() = harness.notificationTest {
        answering { p ->
            if (p == 1) page(notifications(20)) else page(notifications(20, offset = 19))
        }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        val ids = vm.uiState.value.notifications.map { it.id }
        assertEquals(39, ids.size)
        assertEquals(ids.distinct(), ids)
        // The end is measured on the page as it came, not on what survived the de-duplication
        assertFalse(vm.uiState.value.isEndReached)
    }

    /**
     * `isEndReached = incoming.size < PAGE_SIZE`, so an exactly-full last page says "not ended" and
     * the empty page after it is what actually discovers the end.
     */
    @Test
    fun `an exactly-full page is never the end, and the empty one after it is`() = harness.notificationTest {
        answering { p -> if (p == 1) page(notifications(20)) else page(emptyList()) }
        val (vm, _) = startInbox(harness)
        assertFalse(vm.uiState.value.isEndReached)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20, 2 to 20), harness.pageCalls)
        assertTrue(vm.uiState.value.isEndReached)
        assertEquals(20, vm.uiState.value.notifications.size)
    }

    @Test
    fun `a short first page ends the list on the spot`() = harness.notificationTest {
        answering { page(notifications(19)) }
        val (vm, _) = startInbox(harness)

        assertTrue(vm.uiState.value.isEndReached)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1 to 20), harness.pageCalls)
    }

    @Test
    fun `loadMore is refused while the first page is still in flight`() = harness.notificationTest {
        val gate = CompletableDeferred<Unit>()
        answering {
            flow {
                emit(Resource.Loading())
                gate.await()
                emit(Resource.Success(notificationPage(notifications(20))))
            }
        }
        val (vm, _) = startInbox(harness)
        assertTrue(vm.uiState.value.isLoading)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20), harness.pageCalls)
        gate.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun `loadMore is refused while a later page is still in flight`() = harness.notificationTest {
        val gate = CompletableDeferred<Unit>()
        answering { p ->
            if (p == 1) page(notifications(20))
            else flow {
                emit(Resource.Loading())
                gate.await()
                emit(Resource.Success(notificationPage(notifications(20, offset = 20))))
            }
        }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLoadingMore)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20, 2 to 20), harness.pageCalls)
        gate.complete(Unit)
        advanceUntilIdle()
    }

    /** `loadedPages` advances only on success, so a failed page two is retried *as* page two. */
    @Test
    fun `a failed page is asked for again by the same number`() = harness.notificationTest {
        answering { p -> if (p == 1) page(notifications(20)) else failure("500") }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20, 2 to 20, 2 to 20), harness.pageCalls)
    }

    /**
     * `Resource.Idle` is the fourth arm of the sealed class and means "nothing has been asked yet".
     * It is ignored outright — not treated as a loading tick and not as an empty page — so a
     * repository that emits one before its request cannot blank a list already on screen.
     */
    @Test
    fun `an idle tick is ignored rather than read as an empty page`() = harness.notificationTest {
        answering { p ->
            if (p == 1) page(notifications(20))
            else flowOf(Resource.Idle(), Resource.Idle())
        }
        val (vm, effects) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(20, vm.uiState.value.notifications.size)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isLoadingMore)
        assertNull(vm.uiState.value.error)
        assertTrue(toasts(effects).isEmpty())
    }

    // ---- the badge ----

    @Test
    fun `the badge is taken from the page, never counted off the rows`() = harness.notificationTest {
        // Three unread rows on the page, but the caller's whole inbox holds forty-two.
        answering { page(notifications(3), unreadCount = 42) }

        val (vm, _) = startInbox(harness)

        assertEquals(42, vm.uiState.value.unreadCount)
    }

    @Test
    fun `page two's count overwrites page one's, and any local decrement with it`() = harness.notificationTest {
        answering { p ->
            if (p == 1) page(notifications(20), unreadCount = 20)
            else page(notifications(5, offset = 20), unreadCount = 7)
        }
        val (vm, _) = startInbox(harness)

        vm.open(vm.uiState.value.notifications.first())
        advanceUntilIdle()
        assertEquals(19, vm.uiState.value.unreadCount)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(7, vm.uiState.value.unreadCount)
    }

    // ---- failures ----

    @Test
    fun `a failed first page is a message on the screen and nothing else`() = harness.notificationTest {
        answering { failure("Masalah koneksi internet") }

        val (vm, effects) = startInbox(harness)

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertTrue(vm.uiState.value.notifications.isEmpty())
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(toasts(effects).isEmpty())
    }

    /**
     * A failed page two keeps what page one already showed, since there is a list on screen and it is
     * still correct. The failure sits below the rows with Coba lagi, and `error` is left holding
     * whatever it held. A toast would repeat on every retry made offline.
     */
    @Test
    fun `a failed later page keeps the rows and says so on its own row`() = harness.notificationTest {
        answering { p -> if (p == 1) page(notifications(20)) else failure("Server sedang sibuk") }
        val (vm, effects) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(20, vm.uiState.value.notifications.size)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoadingMore)
        assertEquals("Server sedang sibuk", vm.uiState.value.loadMoreError)
        assertTrue(toasts(effects).isEmpty())
    }

    @Test
    fun `a blank failure on a later page still says what failed`() = harness.notificationTest {
        answering { p ->
            if (p == 1) page(notifications(20)) else flowOf(Resource.Loading(), Resource.Error(""))
        }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals("Gagal memuat notifikasi", vm.uiState.value.loadMoreError)
        assertEquals(20, vm.uiState.value.notifications.size)
    }

    @Test
    fun `the row goes once the page is asked for again and lands`() = harness.notificationTest {
        var online = false
        answering { p ->
            when {
                p == 1 -> page(notifications(20))
                online -> page(notifications(20, offset = 20))
                else -> failure("Masalah koneksi internet")
            }
        }
        val (vm, _) = startInbox(harness)
        vm.loadMore()
        advanceUntilIdle()

        online = true
        vm.loadMore()
        advanceUntilIdle()

        assertNull(vm.uiState.value.loadMoreError)
        assertEquals(40, vm.uiState.value.notifications.size)
    }

    @Test
    fun `a refresh clears the row a failed later page left`() = harness.notificationTest {
        answering { p -> if (p == 1) page(notifications(20)) else failure("Masalah koneksi internet") }
        val (vm, _) = startInbox(harness)
        vm.loadMore()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.loadMoreError)
    }

    // ---- open(), the write that does not roll back ----

    @Test
    fun `opening a row hands it to the same channel a tapped push travels on`() = harness.notificationTest {
        val row = appNotification(id = "notif-1", entityId = "letter-9")
        answering { page(listOf(row)) }
        val (vm, _) = startInbox(harness)

        vm.open(row)
        advanceUntilIdle()

        assertEquals(row.toPushMessage(), nextPushTap())
    }

    @Test
    fun `opening an unread row marks it read and takes one off the badge`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        val (vm, _) = startInbox(harness)
        val row = vm.uiState.value.notifications[1]

        vm.open(row)
        advanceUntilIdle()

        assertEquals(listOf(false, true, false), vm.uiState.value.notifications.map { it.isRead })
        assertEquals(2, vm.uiState.value.unreadCount)
        coVerify(exactly = 1) { harness.markRead(row.id, true) }
    }

    /** SG-205: a holiday row is opened and marked read exactly as any other type. */
    @Test
    fun `opening an unread holiday row marks it read and hands it on to the calendar`() = harness.notificationTest {
        val row = appNotification(
            id = "holiday-1",
            type = PushNotificationType.HOLIDAY_CHANGED,
            entityId = "2026-12-25",
        )
        answering { page(listOf(row), unreadCount = 1) }
        val (vm, _) = startInbox(harness)

        vm.open(row)
        advanceUntilIdle()

        assertEquals(row.toPushMessage(), nextPushTap())
        assertTrue(vm.uiState.value.notifications.single().isRead)
        assertEquals(0, vm.uiState.value.unreadCount)
        coVerify(exactly = 1) { harness.markRead("holiday-1", true) }
    }

    @Test
    fun `opening an already-read row navigates but writes nothing`() = harness.notificationTest {
        val row = appNotification(id = "notif-1", isRead = true)
        answering { page(listOf(row), unreadCount = 4) }
        val (vm, _) = startInbox(harness)

        vm.open(row)
        advanceUntilIdle()

        assertEquals(4, vm.uiState.value.unreadCount)
        coVerify(exactly = 0) { harness.markRead(any(), any()) }
        // The navigation still happens — that is what the tap was for.
        assertEquals(row.toPushMessage(), nextPushTap())
    }

    @Test
    fun `the badge never goes below zero`() = harness.notificationTest {
        // A badge the server reports as empty while an unread row is still on screen.
        answering { page(notifications(2), unreadCount = 0) }
        val (vm, _) = startInbox(harness)

        vm.open(vm.uiState.value.notifications.first())
        advanceUntilIdle()

        assertEquals(0, vm.uiState.value.unreadCount)
    }

    /**
     * Unlike the other three writes, a refused read flag is left in place: the row stays read on
     * screen, nothing is said, and the next refresh puts the dot back.
     */
    @Test
    fun `a refused read flag is not rolled back and raises no toast`() = harness.notificationTest {
        answering { page(notifications(2), unreadCount = 2) }
        coEvery { harness.markRead(any(), any()) } returns false
        val (vm, effects) = startInbox(harness)

        vm.open(vm.uiState.value.notifications.first())
        advanceUntilIdle()

        assertTrue(vm.uiState.value.notifications.first().isRead)
        assertEquals(1, vm.uiState.value.unreadCount)
        assertTrue(toasts(effects).isEmpty())
    }

    // ---- markAllAsRead ----

    @Test
    fun `marking all read flips every row and empties the badge`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        val (vm, effects) = startInbox(harness)

        vm.markAllAsRead()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.notifications.all { it.isRead })
        assertEquals(0, vm.uiState.value.unreadCount)
        coVerify(exactly = 1) { harness.markAllRead(true) }
        assertTrue(toasts(effects).isEmpty())
    }

    @Test
    fun `a refused mark-all puts the inbox back exactly as it was`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        coEvery { harness.markAllRead(any()) } returns false
        val (vm, effects) = startInbox(harness)
        val before = vm.uiState.value.notifications

        vm.markAllAsRead()
        advanceUntilIdle()

        assertEquals(before, vm.uiState.value.notifications)
        assertEquals(3, vm.uiState.value.unreadCount)
        assertEquals(listOf("Gagal menandai semua notifikasi"), toasts(effects))
    }

    /** Nothing unread means nothing to ask for — the early return is the assertion. */
    @Test
    fun `marking all read with an empty badge sends no request`() = harness.notificationTest {
        answering { page(notifications(2, isRead = true), unreadCount = 0) }
        val (vm, _) = startInbox(harness)

        vm.markAllAsRead()
        advanceUntilIdle()

        coVerify(exactly = 0) { harness.markAllRead(any()) }
    }

    // ---- delete ----

    @Test
    fun `deleting an unread row takes it off the list and off the badge`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        val (vm, _) = startInbox(harness)
        val row = vm.uiState.value.notifications[1]

        vm.delete(row)
        advanceUntilIdle()

        assertEquals(listOf("notif-1", "notif-3"), vm.uiState.value.notifications.map { it.id })
        assertEquals(2, vm.uiState.value.unreadCount)
        coVerify(exactly = 1) { harness.deleteNotification(row.id) }
    }

    @Test
    fun `deleting a row that was already read leaves the badge alone`() = harness.notificationTest {
        val read = appNotification(id = "notif-1", isRead = true)
        answering { page(listOf(read) + notifications(2, offset = 1), unreadCount = 2) }
        val (vm, _) = startInbox(harness)

        vm.delete(read)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.unreadCount)
        assertEquals(2, vm.uiState.value.notifications.size)
    }

    /**
     * The restore the read flags do not need: a row that only disappeared on screen would come
     * back on the next refresh, which reads as the delete having been ignored, not as having failed.
     */
    @Test
    fun `a refused delete puts the row back and says so`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        coEvery { harness.deleteNotification(any()) } returns false
        val (vm, effects) = startInbox(harness)
        val before = vm.uiState.value.notifications

        vm.delete(before[0])
        advanceUntilIdle()

        assertEquals(before, vm.uiState.value.notifications)
        assertEquals(3, vm.uiState.value.unreadCount)
        assertEquals(listOf("Gagal menghapus notifikasi"), toasts(effects))
    }

    // ---- clearAll ----

    @Test
    fun `clearing empties the inbox and marks it ended`() = harness.notificationTest {
        answering { page(notifications(20), unreadCount = 20) }
        val (vm, effects) = startInbox(harness)

        vm.clearAll()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.notifications.isEmpty())
        assertEquals(0, vm.uiState.value.unreadCount)
        assertTrue(vm.uiState.value.isEndReached)
        coVerify(exactly = 1) { harness.clearNotifications() }
        assertTrue(toasts(effects).isEmpty())
    }

    @Test
    fun `a refused clear restores the rows, the badge, the end flag and the page cursor`() =
        harness.notificationTest {
            answering { p -> page(notifications(20, offset = (p - 1) * 20), unreadCount = 40) }
            coEvery { harness.clearNotifications() } returns false
            val (vm, effects) = startInbox(harness)
            vm.loadMore()
            advanceUntilIdle()
            val before = vm.uiState.value.notifications
            assertEquals(40, before.size)

            vm.clearAll()
            advanceUntilIdle()

            assertEquals(before, vm.uiState.value.notifications)
            assertEquals(40, vm.uiState.value.unreadCount)
            assertFalse(vm.uiState.value.isEndReached)
            assertEquals(listOf("Gagal mengosongkan notifikasi"), toasts(effects))

            // `loadedPages` came back too: the next page asked for is three, not two.
            vm.loadMore()
            advanceUntilIdle()
            assertEquals(listOf(1 to 20, 2 to 20, 3 to 20), harness.pageCalls)
        }

    @Test
    fun `clearing an inbox that is already empty sends no request`() = harness.notificationTest {
        answering { page(emptyList()) }
        val (vm, _) = startInbox(harness)

        vm.clearAll()
        advanceUntilIdle()

        coVerify(exactly = 0) { harness.clearNotifications() }
    }

    // ---- the foreground-push collector started in init ----

    /**
     * A push that lands while the app is in the foreground is a "something changed" hint, so the
     * bell re-reads rather than trying to splice the new row in — the badge would be one event
     * stale until the next launch otherwise.
     */
    @Test
    fun `a foreground push makes the inbox re-read itself from page one`() = harness.notificationTest {
        answering { page(notifications(3), unreadCount = 3) }
        val (vm, _) = startInbox(harness)
        assertEquals(listOf(1 to 20), harness.pageCalls)

        PushInboxEvent.emit()
        advanceUntilIdle()

        assertEquals(listOf(1 to 20, 1 to 20), harness.pageCalls)
        assertEquals(3, vm.uiState.value.notifications.size)
    }

    // ---- a refresh over a later page in flight ----

    @Test
    fun `a later page that fails after a refresh leaves no row under the new list`() = harness.notificationTest {
        val pageTwo = CompletableDeferred<Unit>()
        answering { p ->
            if (p == 1) page(notifications(20))
            else flow {
                emit(Resource.Loading())
                pageTwo.await()
                emit(Resource.Error("Tidak dapat terhubung ke server"))
            }
        }
        val (vm, _) = startInbox(harness)
        vm.loadMore()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()
        pageTwo.complete(Unit)
        advanceUntilIdle()

        assertNull(vm.uiState.value.loadMoreError)
        assertFalse("the dropped page must not hold loadMore back", vm.uiState.value.isLoadingMore)
        assertEquals(20, vm.uiState.value.notifications.size)
    }

    @Test
    fun `a later page that lands after a refresh is not appended to the new list`() = harness.notificationTest {
        val pageTwo = CompletableDeferred<Unit>()
        answering { p ->
            if (p == 1) page(notifications(20))
            else flow {
                emit(Resource.Loading())
                pageTwo.await()
                emit(Resource.Success(notificationPage(notifications(20, offset = 20), 0)))
            }
        }
        val (vm, _) = startInbox(harness)
        vm.loadMore()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()
        pageTwo.complete(Unit)
        advanceUntilIdle()

        assertEquals(20, vm.uiState.value.notifications.size)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals("the cursor is the new list's, so page two is asked again", 2, harness.pageCalls.last().first)
    }

    @Test
    fun `a page of rows already shown still counts as landed`() = harness.notificationTest {
        answering { page(notifications(20)) }
        val (vm, _) = startInbox(harness)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(20, vm.uiState.value.notifications.size)
        assertEquals(2, vm.uiState.value.pagesLanded)
    }

    @Test
    fun `a delete does not count as a landed page`() = harness.notificationTest {
        answering { page(notifications(20)) }
        val (vm, _) = startInbox(harness)

        vm.delete(vm.uiState.value.notifications.last())
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.pagesLanded)
    }
}
