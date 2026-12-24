package com.android.feature.lms.ui.coursedetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

internal enum class DragStep { NONE, SWAPPED, PAST_TOP, PAST_BOTTOM }

/**
 * The order a [DragReorderColumn] shows and the drag that changes it. One instance lasts as long as the column: a
 * row keeps the gesture handler of its first touch, so a state replaced later would leave that row dragging in an
 * old list (SG-760).
 */
@Stable
internal class DragReorderState<T : Any>(items: List<T>, private val keyOf: (T) -> Any) {

    private var latest = items

    // The order at the start of the drag: the row has moved if this changed, not if the caller's list did.
    private var lifted = items
    private val heights = mutableMapOf<Any, Int>()

    var order by mutableStateOf(items)
        private set

    var draggedKey by mutableStateOf<Any?>(null)
        private set

    var dragOffset by mutableFloatStateOf(0f)
        private set

    /** Takes the caller's list. One that arrives during a drag waits for its end, or the row would leave the finger. */
    fun sync(items: List<T>) {
        if (items == latest) return
        latest = items
        if (draggedKey == null) order = items
    }

    fun measured(key: Any, height: Int) {
        heights[key] = height
    }

    fun start(key: Any) {
        // A second finger took over: the first row goes back, its drag never ended.
        if (draggedKey != null) order = latest
        lifted = order
        draggedKey = key
        dragOffset = 0f
    }

    /** Moves the row by [dy]. Past an edge nothing changes until the caller hands the row off. */
    fun drag(key: Any, dy: Float): DragStep {
        if (key != draggedKey) return DragStep.NONE
        dragOffset += dy
        val height = heights[key] ?: return DragStep.NONE
        val step = when {
            dragOffset > height / 2f -> 1
            dragOffset < -height / 2f -> -1
            else -> return DragStep.NONE
        }
        val from = order.indexOfFirst { keyOf(it) == key }
        if (from < 0) return DragStep.NONE
        val neighbour = order.getOrNull(from + step)
            ?: return if (step > 0) DragStep.PAST_BOTTOM else DragStep.PAST_TOP
        order = order.toMutableList().apply { add(from + step, removeAt(from)) }
        dragOffset -= step * (heights[keyOf(neighbour)] ?: height)
        return DragStep.SWAPPED
    }

    /** Ends the drag because the row goes to another column. */
    fun handOff(key: Any): T? {
        if (key != draggedKey) return null
        draggedKey = null
        return order.firstOrNull { keyOf(it) == key }
    }

    /** Ends the drag. Returns the new order, or null when the row is back where it was. */
    fun drop(key: Any): List<T>? {
        if (key != draggedKey) return null
        draggedKey = null
        val dropped = if (order == lifted) latest else droppedInto(latest, key)
        order = dropped
        return dropped.takeIf { it.map(keyOf) != latest.map(keyOf) }
    }

    fun cancel(key: Any) {
        if (key != draggedKey) return
        draggedKey = null
        order = latest
    }

    /** Shows the caller's list again, for a drop it did not keep: a revert this fast never shows up as a new list. */
    fun settle() {
        if (draggedKey == null) order = latest
    }

    // Only the dragged row moves, behind the row it was dropped behind: a list that arrived meanwhile keeps the rest.
    private fun droppedInto(items: List<T>, key: Any): List<T> {
        val row = items.firstOrNull { keyOf(it) == key } ?: return items
        val rest = items.filterNot { keyOf(it) == key }
        val above = order.takeWhile { keyOf(it) != key }.map(keyOf)
        val behind = rest.map(keyOf).let { keys -> above.lastOrNull { it in keys }?.let(keys::indexOf) ?: -1 }
        return rest.toMutableList().apply { add(behind + 1, row) }
    }
}

/** Never keyed on [items]: a row would go on dragging in the state of its first touch (SG-760). */
@Composable
internal fun <T : Any> rememberDragReorderState(items: List<T>, keyOf: (T) -> Any): DragReorderState<T> {
    val state = remember { DragReorderState(items, keyOf) }
    // In composition, as rememberUpdatedState does it, so a new list is on screen in the same frame.
    state.sync(items)
    return state
}
