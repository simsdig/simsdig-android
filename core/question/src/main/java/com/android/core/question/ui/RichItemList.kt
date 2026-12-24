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
import androidx.compose.ui.unit.dp

/**
 * The items of a list beside their markers, which stand in a column as wide as the widest one, so 9 and 10 line up.
 * [marker] and [content] draw the text the way the page does.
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
            .toDp()
        val list = subcompose("items") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    Row(modifier = if (mergeItems) Modifier.semantics(mergeDescendants = true) {} else Modifier) {
                        // A picture has no line of text to stand on, and the text below it is not the first line.
                        val startsWithPicture = item.content.firstOrNull() is RichNode.Image
                        val line = if (startsWithPicture) Modifier else Modifier.alignByBaseline()
                        Box(modifier = line.width(markerWidth), contentAlignment = Alignment.TopEnd) {
                            marker(item.marker)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = line.weight(1f)) { content(item.content) }
                    }
                }
            }
        }.single().measure(constraints)
        layout(list.width, list.height) { list.placeRelative(0, 0) }
    }
}
