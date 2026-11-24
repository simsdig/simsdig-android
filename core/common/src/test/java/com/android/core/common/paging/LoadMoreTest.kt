package com.android.core.common.paging

import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadMoreTest {

    private val threshold = 5

    private fun scroll(
        lastVisibleIndex: Int?,
        rowCount: Int = 25,
        hasMore: Boolean = true,
        loading: Boolean = false,
        landed: Int = rowCount,
        gesture: Int = 0,
    ) = ListScroll(
        lastVisibleIndex = lastVisibleIndex,
        rowCount = rowCount,
        hasMore = hasMore,
        loading = loading,
        landed = landed,
        gesture = gesture,
    )

    private suspend fun requestsFor(vararg scrolls: ListScroll): Int =
        flowOf(*scrolls).loadMoreRequests(threshold).count()

    @Test
    fun `the list asks for more once the last visible row is within the prefetch distance of the end`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 19, rowCount = 25, threshold = 5, hasMore = true, loading = false))
        assertTrue(shouldLoadMore(lastVisibleIndex = 20, rowCount = 25, threshold = 5, hasMore = true, loading = false))
    }

    @Test
    fun `the list never asks for more while a page is loading`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 24, rowCount = 25, threshold = 5, hasMore = true, loading = true))
    }

    @Test
    fun `the list never asks for more after the last page or before it has been laid out`() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 24, rowCount = 25, threshold = 5, hasMore = false, loading = false))
        assertFalse(shouldLoadMore(lastVisibleIndex = null, rowCount = 25, threshold = 5, hasMore = true, loading = false))
    }

    @Test
    fun `every page re-arms the trigger, so page three loads without scrolling back up`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 10),
            scroll(lastVisibleIndex = 20),
            scroll(lastVisibleIndex = 22, loading = true),
            scroll(lastVisibleIndex = 24, rowCount = 50),
            scroll(lastVisibleIndex = 45, rowCount = 50),
            scroll(lastVisibleIndex = 47, rowCount = 50, loading = true),
            scroll(lastVisibleIndex = 49, rowCount = 75),
            scroll(lastVisibleIndex = 70, rowCount = 75),
        )

        assertEquals("pages two, three and four", 3, requests)
    }

    @Test
    fun `a page that still ends on screen asks for the next one straight away`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 25),
            scroll(lastVisibleIndex = 26, loading = true),
            scroll(lastVisibleIndex = 28, rowCount = 28),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `a failed append is not retried on its own while the list sits still`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 25),
            scroll(lastVisibleIndex = 26, loading = true),
            scroll(lastVisibleIndex = 26),
            scroll(lastVisibleIndex = 25),
        )

        assertEquals("the spinner leaving the footer is not a scroll, or every failure would ask again", 1, requests)
    }

    @Test
    fun `scrolling after a failed append retries it without leaving the end of the list`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 25),
            scroll(lastVisibleIndex = 26, loading = true),
            scroll(lastVisibleIndex = 25),
            scroll(lastVisibleIndex = 23),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `leaving the end of the list and coming back asks again`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 20),
            scroll(lastVisibleIndex = 21, loading = true),
            scroll(lastVisibleIndex = 20),
            scroll(lastVisibleIndex = 10),
            scroll(lastVisibleIndex = 20),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `nothing is asked for while a page is in flight, however far the user scrolls`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 20, loading = true),
            scroll(lastVisibleIndex = 24, loading = true),
        )

        assertEquals(0, requests)
    }

    @Test
    fun `reaching the end while a page is loading asks for more once it has finished`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 24, loading = true),
            scroll(lastVisibleIndex = 24),
        )

        assertEquals(1, requests)
    }

    @Test
    fun `an empty list never asks for more, so a failed first page is not asked for again on its own`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 0, rowCount = 0, loading = true),
            scroll(lastVisibleIndex = 0, rowCount = 0),
        )

        assertEquals(0, requests)
    }

    /** Pengumuman's search box can filter out every row a page brings. */
    @Test
    fun `a page that lands with no row on screen still re-arms the trigger`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 3, rowCount = 4, landed = 1),
            scroll(lastVisibleIndex = 3, rowCount = 4, landed = 1, loading = true),
            scroll(lastVisibleIndex = 3, rowCount = 4, landed = 2),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `headers above the rows and footers below them do not count as a scroll`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 27, rowCount = 28, landed = 1),
            scroll(lastVisibleIndex = 29, rowCount = 28, landed = 1, loading = true),
            scroll(lastVisibleIndex = 30, rowCount = 28, landed = 1),
            scroll(lastVisibleIndex = 29, rowCount = 28, landed = 1),
        )

        assertEquals("the error row replacing the spinner below the rows is not a scroll", 1, requests)
    }

    /** A Pengumuman card is about a screen tall, so a short scroll keeps the same last visible row. */
    @Test
    fun `a new scroll gesture at the end asks again after a failure, holding still does not`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 25),
            scroll(lastVisibleIndex = 26, loading = true),
            scroll(lastVisibleIndex = 26),
            scroll(lastVisibleIndex = 26),
            scroll(lastVisibleIndex = 26, gesture = 1),
            scroll(lastVisibleIndex = 26, gesture = 1),
        )

        assertEquals(2, requests)
    }

    @Test
    fun `a gesture far from the end asks for nothing`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 5, gesture = 1),
            scroll(lastVisibleIndex = 6, gesture = 2),
        )

        assertEquals(0, requests)
    }

    @Test
    fun `a list that left the screen asks for nothing on its last layout`() = runTest {
        val requests = requestsFor(
            scroll(lastVisibleIndex = 6, rowCount = 0, landed = 1),
            scroll(lastVisibleIndex = 6, rowCount = 0, landed = 2),
            scroll(lastVisibleIndex = 6, rowCount = 0, landed = 2, gesture = 1),
        )

        assertEquals(0, requests)
    }
}
