package com.android.feature.directory.ui.list

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

internal data class DirectoryListScroll(
    val lastVisibleIndex: Int?,
    val loadedCount: Int,
    val hasMore: Boolean,
    val loading: Boolean,
)

internal data class LoadMoreRequest(val loadedCount: Int, val lastVisibleRow: Int)

internal fun shouldLoadMore(
    lastVisibleIndex: Int?,
    loadedCount: Int,
    threshold: Int,
    hasMore: Boolean,
    loading: Boolean,
): Boolean =
    lastVisibleIndex != null && hasMore && !loading && lastVisibleIndex >= loadedCount - threshold

internal fun Flow<DirectoryListScroll>.loadMoreRequests(threshold: Int): Flow<LoadMoreRequest> =
    filterNot { it.loading }
        .map { scroll ->
            scroll.lastVisibleIndex
                ?.takeIf { shouldLoadMore(it, scroll.loadedCount, threshold, scroll.hasMore, scroll.loading) }
                ?.let { LoadMoreRequest(scroll.loadedCount, minOf(it, scroll.loadedCount - 1)) }
        }
        .distinctUntilChanged()
        .filterNotNull()
