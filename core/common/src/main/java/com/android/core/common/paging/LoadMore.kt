package com.android.core.common.paging

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * What a paged list shows at one moment, read from its `LazyListState` and its UI state.
 *
 * @param lastVisibleIndex the last item laid out, or null before the first layout.
 * @param rowCount the items up to and including the last loaded row. Headers above the rows count,
 *   footers below them do not.
 * @param loaded how many rows have arrived from the server. It differs from [rowCount] when the screen
 *   filters or adds headers, and it is what tells a page that landed apart from a page that failed.
 * @param gesture counts the scroll gestures the reader has started, so a new one can ask again even
 *   where the last visible row stays the same, as it does when a row is taller than the screen.
 */
data class ListScroll(
    val lastVisibleIndex: Int?,
    val rowCount: Int,
    val hasMore: Boolean,
    val loading: Boolean,
    val loaded: Int = rowCount,
    val gesture: Int = 0,
)

data class LoadMoreRequest(val loaded: Int, val lastVisibleRow: Int, val gesture: Int)

fun shouldLoadMore(
    lastVisibleIndex: Int?,
    rowCount: Int,
    threshold: Int,
    hasMore: Boolean,
    loading: Boolean,
): Boolean =
    lastVisibleIndex != null && hasMore && !loading && lastVisibleIndex >= rowCount - threshold

/**
 * One request per page that lands and per scroll near the end, not per frame.
 *
 * A `LaunchedEffect` keyed on "near the end" restarts only when that flips, so it missed a page that
 * fails while the reader stays at the bottom, and a first page short enough to end on screen. Here a
 * landed page changes [ListScroll.loaded] and asks again, and a scroll after a failure, a new gesture
 * or a move of the last visible row, asks again. Footers are clamped onto the last row, so the spinner
 * leaving after a failure is not a scroll, or an offline list would ask in a loop.
 */
fun Flow<ListScroll>.loadMoreRequests(threshold: Int): Flow<LoadMoreRequest> =
    filterNot { it.loading }
        .map { scroll ->
            // An empty list has nothing to extend: a first page that failed is the screen's own error
            // state with its retry, not a reason to ask for page one again on its own.
            scroll.lastVisibleIndex
                ?.takeIf { scroll.loaded > 0 }
                ?.takeIf { shouldLoadMore(it, scroll.rowCount, threshold, scroll.hasMore, scroll.loading) }
                ?.let { LoadMoreRequest(scroll.loaded, minOf(it, scroll.rowCount - 1), scroll.gesture) }
        }
        .distinctUntilChanged()
        .filterNotNull()
