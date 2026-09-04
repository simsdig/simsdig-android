package com.android.core.designsystem.adaptive

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.android.core.designsystem.components.Dimens

/**
 * Caps a column of content at [max] and centres it in the space left over.
 *
 * ### What it does, exactly
 *
 * The modifier looks at the width its parent offers. If that is [max] or less - every phone in
 * portrait, since the default cap is wider than any of them - it measures and places its content
 * with the parent's constraints untouched: a no-op, byte for byte. If the parent offers more, the
 * content is measured with `maxWidth = max`, and the modifier itself takes the *full* width
 * offered and places the content in the middle of it. Taking the full width is what centres it:
 * a plain `widthIn(max = ...)` would hand a 640dp box back to the parent to align, and a `Column`
 * aligns it to the start. Under an unbounded width (a horizontal scroller) it does nothing, since
 * there is no space to centre in.
 *
 * Because it never reads the window, it is a plain `Modifier` extension, not a composable, and it
 * costs nothing on a phone.
 *
 * ### Where in the chain
 *
 * After the modifiers that belong to the *screen* (`fillMaxWidth()`, the screen's own
 * `padding(horizontal = ...)`), before the modifiers that draw the *content* (`background`,
 * `border`, `shadow`, `clip`), so the card chrome hugs the 640dp column rather than the 1280dp
 * strip behind it:
 * ```
 * Column(
 *     modifier = Modifier
 *         .fillMaxWidth()
 *         .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
 *         .contentWidth()
 *         .background(BackgroundPaperLight, RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
 * ) { ... }
 * ```
 * In a `LazyColumn`, put it on each item's content rather than on the list, so a full-bleed
 * header or divider can still span the screen while the fields do not. `Modifier.weight(...)`
 * passed by a caller keeps working in either position, since the modifier reports the full width
 * to its parent.
 *
 * The design system's own inputs, buttons, search bar and profile cards already carry it, so a
 * form built from them is bounded even on a screen nobody has laid out for a tablet yet; a screen
 * that wraps its whole form in `contentWidth()` makes those inner caps no-ops again.
 *
 * For a wrap-content element whose parent already centres it - a toast, a chip - a plain
 * `widthIn(max = Dimens.MAX_CONTENT_WIDTH)` is enough, and is what the toast uses.
 */
fun Modifier.contentWidth(max: Dp = Dimens.MAX_CONTENT_WIDTH): Modifier =
    this then ContentWidthElement(max)

/**
 * [contentWidth] at [Dimens.MAX_READING_WIDTH], for long-form prose - an announcement body, an
 * assignment description, a letter - where the column also carries inline images and attachment
 * cards. A form takes [contentWidth]; text a person reads top to bottom takes this.
 */
fun Modifier.readingWidth(): Modifier = contentWidth(Dimens.MAX_READING_WIDTH)

/**
 * The arithmetic behind [contentWidth], kept free of Compose's node machinery so it can be
 * unit-tested: which constraints the content is measured with, how wide the modifier reports
 * itself, and where the content sits.
 */
internal object ContentWidthLayout {

    /** True only when the parent offers a bounded width above [capPx]; otherwise a no-op. */
    fun applies(constraints: Constraints, capPx: Int): Boolean =
        constraints.hasBoundedWidth && constraints.maxWidth > capPx

    fun childConstraints(constraints: Constraints, capPx: Int): Constraints =
        if (applies(constraints, capPx)) {
            constraints.copy(minWidth = minOf(constraints.minWidth, capPx), maxWidth = capPx)
        } else {
            constraints
        }

    fun width(constraints: Constraints, capPx: Int, childWidth: Int): Int =
        if (applies(constraints, capPx)) constraints.maxWidth else childWidth

    fun offsetX(width: Int, childWidth: Int): Int = (width - childWidth) / 2
}

private class ContentWidthElement(val max: Dp) : ModifierNodeElement<ContentWidthNode>() {
    override fun create() = ContentWidthNode(max)

    override fun update(node: ContentWidthNode) {
        node.max = max
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "contentWidth"
        properties["max"] = max
    }

    override fun equals(other: Any?) = other is ContentWidthElement && other.max == max

    override fun hashCode() = max.hashCode()
}

private class ContentWidthNode(var max: Dp) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val capPx = max.roundToPx()
        val placeable = measurable.measure(ContentWidthLayout.childConstraints(constraints, capPx))
        val width = ContentWidthLayout.width(constraints, capPx, placeable.width)
        return layout(width, placeable.height) {
            placeable.placeRelative(ContentWidthLayout.offsetX(width, placeable.width), 0)
        }
    }
}
