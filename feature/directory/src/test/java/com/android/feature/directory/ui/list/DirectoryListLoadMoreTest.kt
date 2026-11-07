package com.android.feature.directory.ui.list

import com.android.feature.directory.directoryScroll
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryListLoadMoreTest {

    private val threshold = DirectoryListViewModel.PREFETCH_DISTANCE

    private suspend fun requestsFor(vararg scrolls: DirectoryListScroll): Int =
        flowOf(*scrolls).loadMoreRequests(threshold).count()

    @Test
    fun `the list asks for more once the last visible row is within the prefetch distance of the end`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 19, loadedCount = 25, threshold = 5, hasMore = true, loading = false))
        assertTrue(shouldLoadMore(lastVisibleIndex = 20, loadedCount = 25, threshold = 5, hasMore = true, loading = false))
    }

    @Test
    fun `the list never asks for more while a page is loading`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 24, loadedCount = 25, threshold = 5, hasMore = true, loading = true))
    }

    @Test
    fun `the list never asks for more after the last page or before it has been laid out`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 24, loadedCount = 25, threshold = 5, hasMore = false, loading = false))
        assertFalse(shouldLoadMore(lastVisibleIndex = null, loadedCount = 25, threshold = 5, hasMore = true, loading = false))
    }

    @Test
    fun `every page re-arms the trigger, so page three loads without scrolling back up`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 10),
            directoryScroll(lastVisibleIndex = 20),
            directoryScroll(lastVisibleIndex = 22, loading = true),
            directoryScroll(lastVisibleIndex = 24, loadedCount = 50),
            directoryScroll(lastVisibleIndex = 45, loadedCount = 50),
            directoryScroll(lastVisibleIndex = 47, loadedCount = 50, loading = true),
            directoryScroll(lastVisibleIndex = 49, loadedCount = 75),
            directoryScroll(lastVisibleIndex = 70, loadedCount = 75),
        )

        assertEquals("pages two, three and four", 3, requests)
    }

    @Test
    fun `a page that still ends on screen asks for the next one straight away`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 25),
            directoryScroll(lastVisibleIndex = 26, loading = true),
            directoryScroll(lastVisibleIndex = 28, loadedCount = 28),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `a failed append is not retried on its own while the list sits still`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 25),
            directoryScroll(lastVisibleIndex = 26, loading = true),
            directoryScroll(lastVisibleIndex = 26),
            directoryScroll(lastVisibleIndex = 25),
        )

        assertEquals("the spinner leaving the footer is not a scroll, or every failure would ask again", 1, requests)
    }

    @Test
    fun `scrolling after a failed append retries it without leaving the end of the list`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 25),
            directoryScroll(lastVisibleIndex = 26, loading = true),
            directoryScroll(lastVisibleIndex = 25),
            directoryScroll(lastVisibleIndex = 23),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `leaving the end of the list and coming back asks again`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 20),
            directoryScroll(lastVisibleIndex = 21, loading = true),
            directoryScroll(lastVisibleIndex = 20),
            directoryScroll(lastVisibleIndex = 10),
            directoryScroll(lastVisibleIndex = 20),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `nothing is asked for while a page is in flight, however far the user scrolls`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 20, loading = true),
            directoryScroll(lastVisibleIndex = 24, loading = true),
        )

        assertEquals(0, requests)
    }

    @Test
    fun `reaching the end while a page is loading asks for more once it has finished`() = runTest {
        val requests = requestsFor(
            directoryScroll(lastVisibleIndex = 24, loading = true),
            directoryScroll(lastVisibleIndex = 24),
        )

        assertEquals(1, requests)
    }
}
