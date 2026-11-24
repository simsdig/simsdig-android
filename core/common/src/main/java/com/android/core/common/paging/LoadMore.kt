package com.android.core.common.paging

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * A paged list at one moment: the last item laid out, the items up to and including the last row
 * (headers above count, footers below do not), a value that moves whenever a page lands, and the
 * scroll gestures started so far.
 */
data class ListScroll(
    val lastVisibleIndex: Int?,
    val rowCount: Int,
    val hasMore: Boolean,
    val loading: Boolean,
    val landed: Int = rowCount,
    val gesture: Int = 0,
)

data class LoadMoreRequest(val landed: Int, val lastVisibleRow: Int, val gesture: Int)

fun shouldLoadMore(
    lastVisibleIndex: Int?,
    rowCount: Int,
    threshold: Int,
    hasMore: Boolean,
    loading: Boolean,
): Boolean =
    lastVisibleIndex != null && hasMore && !loading && lastVisibleIndex >= rowCount - threshold

/**
 * Asks once near the end per landed page, per move of the last visible row and per new gesture, so a
 * list holding still after a failure never asks in a loop. Footers are clamped onto the last row.
 */
fun Flow<ListScroll>.loadMoreRequests(threshold: Int): Flow<LoadMoreRequest> =
    filterNot { it.loading }
        .map { scroll ->
            // No rows means no list to extend: a failed first page has its own retry, and a list that left
            // the screen keeps its last layout, which would otherwise read as sitting at the end.
            scroll.lastVisibleIndex
                ?.takeIf { scroll.rowCount > 0 }
                ?.takeIf { shouldLoadMore(it, scroll.rowCount, threshold, scroll.hasMore, scroll.loading) }
                ?.let { LoadMoreRequest(scroll.landed, minOf(it, scroll.rowCount - 1), scroll.gesture) }
        }
        .distinctUntilChanged()
        .filterNotNull()
