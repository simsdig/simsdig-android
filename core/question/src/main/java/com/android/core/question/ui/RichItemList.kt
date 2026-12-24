package com.android.core.question.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val MARKER_GAP = 8.dp

/** Room for about ten letters, at the reader's font size. */
internal fun Density.minItemTextWidth(): Int = (16.sp.toPx() * 5).toInt()

/**
 * The width the text of an item gets in a list that is [width] wide: what [indent], the marker and its gap, leaves. All
 * of it when that would be less than [minimum], or a list deep inside others would have no room left for its text.
 */
internal fun itemTextWidth(width: Int, indent: Int, minimum: Int): Int =
    if (width - indent >= minimum) width - indent else width

/**
 * The items of a list beside their markers, which stand in a column as wide as the widest one, so 9 and 10 line up.
 * Where that leaves too little room for the text, the marker stands above it. [marker] and [content] draw the text the
 * way the page does.
 *
 * @param mergeItems a screen reader takes an item as one stop. Off inside an answer option, which is one stop itself,
 * and for native text views: they cannot be merged, so a merged item would be skipped.
 */
@Composable
fun RichItemList(
    items: List<RichNode.Item>,
    mergeItems: Boolean = true,
    marker: @Composable (String) -> Unit,
    content: @Composable (List<RichNode>) -> Unit,
) {
    SubcomposeLayout { constraints ->
        val markerWidth = subcompose("markers") { items.map { it.marker }.distinct().forEach { marker(it) } }
            .maxOf { it.measure(Constraints()).width }
        val width = constraints.maxWidth
        val isBeside = itemTextWidth(width, markerWidth + MARKER_GAP.roundToPx(), minItemTextWidth()) < width
        val list = subcompose("items") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    val itemModifier = if (mergeItems) Modifier.semantics(mergeDescendants = true) {} else Modifier
                    if (isBeside) {
                        ItemRow(item, markerWidth.toDp(), itemModifier, marker, content)
                    } else {
                        Column(modifier = itemModifier) {
                            if (item.marker.isNotEmpty()) marker(item.marker)
                            content(item.content)
                        }
                    }
                }
            }
        }.single().measure(constraints)
        layout(list.width, list.height) { list.placeRelative(0, 0) }
    }
}

@Composable
private fun ItemRow(
    item: RichNode.Item,
    markerWidth: Dp,
    modifier: Modifier,
    marker: @Composable (String) -> Unit,
    content: @Composable (List<RichNode>) -> Unit,
) {
    Row(modifier = modifier) {
        // A picture has no line of text to stand on, and the text below it is not the first line.
        val startsWithPicture = item.content.firstOrNull() is RichNode.Image
        val line = if (startsWithPicture) Modifier else Modifier.alignByBaseline()
        Box(modifier = line.width(markerWidth), contentAlignment = Alignment.TopEnd) { marker(item.marker) }
        Spacer(Modifier.width(MARKER_GAP))
        Box(modifier = line.weight(1f)) { content(item.content) }
    }
}
