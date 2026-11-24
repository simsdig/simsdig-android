package com.android.core.designsystem.components.paging

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.android.core.common.paging.ListScroll
import com.android.core.common.paging.loadMoreRequests
import kotlinx.coroutines.flow.filter

/**
 * Asks for the next page as the end of [listState] comes near. The rules are in
 * [loadMoreRequests]. The state is read through `rememberUpdatedState`, so a page that lands while the
 * effect runs is seen instead of the values it started with.
 *
 * @param rowCount the items up to and including the last loaded row, headers above them included.
 * @param loaded the rows the server has sent so far.
 * @param loading true while any page of the list, the first one included, is on its way.
 */
@Composable
fun LoadMoreEffect(
    listState: LazyListState,
    rowCount: Int,
    loaded: Int,
    hasMore: Boolean,
    loading: Boolean,
    threshold: Int,
    onLoadMore: () -> Unit,
) {
    val scroll by rememberUpdatedState(
        ListScroll(lastVisibleIndex = null, rowCount = rowCount, hasMore = hasMore, loading = loading, loaded = loaded),
    )
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    var gestures by remember(listState) { mutableIntStateOf(0) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { it }
            .collect { gestures++ }
    }
    LaunchedEffect(listState, threshold) {
        snapshotFlow {
            scroll.copy(
                lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index,
                gesture = gestures,
            )
        }
            .loadMoreRequests(threshold)
            .collect { currentOnLoadMore() }
    }
}
