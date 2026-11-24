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
 * Calls [onLoadMore] as the end of [listState] comes near, by the rules of [loadMoreRequests].
 * [landed] must move whenever a page lands, and [loading] covers every page, the first included.
 */
@Composable
fun LoadMoreEffect(
    listState: LazyListState,
    rowCount: Int,
    landed: Int,
    hasMore: Boolean,
    loading: Boolean,
    threshold: Int,
    onLoadMore: () -> Unit,
) {
    val scroll by rememberUpdatedState(
        ListScroll(lastVisibleIndex = null, rowCount = rowCount, hasMore = hasMore, loading = loading, landed = landed),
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
