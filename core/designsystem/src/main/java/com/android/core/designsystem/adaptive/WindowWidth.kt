package com.android.core.designsystem.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * The window's width bucket: Material 3's three breakpoints, and the only notion of "tablet"
 * this app has.
 *
 * | Bucket     | Window width  | What that is in practice                                              |
 * |------------|---------------|-----------------------------------------------------------------------|
 * | [COMPACT]  | under 600dp   | every phone in portrait; a phone-sized split-screen pane               |
 * | [MEDIUM]   | 600dp - 839dp | a tablet held upright, an unfolded foldable, half of a landscape tablet |
 * | [EXPANDED] | 840dp and up  | a tablet on its side, a desktop or Chromebook window                   |
 *
 * It is the *window*, not the screen: in split screen or a freeform window the bucket follows
 * the space the app actually has, and it can change while the app is running.
 *
 * ### Which helper to reach for
 *
 * - A form, a settings list, a single column of cards, a full-width button: do not read the
 *   bucket at all. Put [contentWidth] on the column; it is capped at [Dimens.MAX_CONTENT_WIDTH]
 *   and centred, and it does nothing on a phone.
 * - A body of prose with its images and attachments: [readingWidth], the same idea at
 *   [Dimens.MAX_READING_WIDTH].
 * - A grid of cards or tiles: [adaptiveColumns] gives the column count; feed it to
 *   `GridCells.Fixed(...)` or to `chunked(...)`.
 * - Anything that genuinely changes shape - two panes side by side, a row of stats instead of a
 *   stack - branch on [rememberWindowWidth] once, near the top of the `*Content` composable, and
 *   pass the result down. Treat [COMPACT] as today's phone layout and leave it exactly as it is.
 *
 * Do not read `LocalConfiguration` or wrap a screen in `BoxWithConstraints` to make a layout
 * decision; both measure something other than the window. Only `:core:designsystem` compiles
 * against the window size class library, so every module ends up with the same three buckets.
 */
enum class WindowWidth {
    COMPACT,
    MEDIUM,
    EXPANDED;

    companion object {
        /**
         * The bucket for a window [width] wide, using Material 3's own thresholds (600dp and
         * 840dp) so there is exactly one definition of them. Exists for tests and for the rare
         * container that has measured its own width; on screen, call [rememberWindowWidth].
         */
        @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
        fun fromWidth(width: Dp): WindowWidth =
            WindowSizeClass.calculateFromSize(DpSize(width, 0.dp)).widthSizeClass.toWindowWidth()
    }
}

/**
 * The current window's [WindowWidth]. Recomposes when the window is resized - a fold, a
 * rotation, a split-screen drag - because it observes the configuration the same way
 * `calculateWindowSizeClass` does.
 *
 * Measured from the hosting [Activity]'s window through the Material 3 window size class
 * library. Where there is no Activity - a `@Preview`, whose width comes from its `device` spec
 * (see [AdaptivePreviews]) - the configuration's `screenWidthDp` stands in.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberWindowWidth(): WindowWidth {
    val activity = LocalContext.current.findActivity()
    val sizeClass = if (activity != null) {
        calculateWindowSizeClass(activity)
    } else {
        val configuration = LocalConfiguration.current
        WindowSizeClass.calculateFromSize(
            DpSize(configuration.screenWidthDp.dp, configuration.screenHeightDp.dp)
        )
    }
    return sizeClass.widthSizeClass.toWindowWidth()
}

/**
 * Column count for a grid of cards or tiles, from the current [WindowWidth].
 *
 * [compact] is what the grid has on a phone today; [medium] and [expanded] default to two and
 * three times that, which suits a two-column card grid (2 / 4 / 6). A grid that is already dense
 * on a phone - the four-tile home menu, a five-column answer palette - should pass its own
 * [medium] and [expanded] rather than accept 8 / 12 or 10 / 15.
 *
 * Works with both grid styles in the app:
 * ```
 * LazyVerticalGrid(columns = GridCells.Fixed(adaptiveColumns(compact = 2))) { ... }
 *
 * val columns = adaptiveColumns(compact = 4, medium = 6, expanded = 8)
 * items.chunked(columns).forEach { rowItems -> Row { ... } }
 * ```
 * Call it once, at the top of the composable that owns the grid, not inside an `items {}` lambda.
 */
@Composable
fun adaptiveColumns(compact: Int, medium: Int = compact * 2, expanded: Int = compact * 3): Int =
    rememberWindowWidth().columns(compact, medium, expanded)

/**
 * The non-composable half of [adaptiveColumns], for a caller that already holds the bucket (one
 * [rememberWindowWidth] at the top of a `*Content`, passed down) and for tests. Same defaults.
 */
fun WindowWidth.columns(compact: Int, medium: Int = compact * 2, expanded: Int = compact * 3): Int {
    require(compact >= 1 && medium >= 1 && expanded >= 1) {
        "A grid needs at least one column (compact=$compact, medium=$medium, expanded=$expanded)"
    }
    return when (this) {
        WindowWidth.COMPACT -> compact
        WindowWidth.MEDIUM -> medium
        WindowWidth.EXPANDED -> expanded
    }
}

private fun WindowWidthSizeClass.toWindowWidth(): WindowWidth = when (this) {
    WindowWidthSizeClass.Compact -> WindowWidth.COMPACT
    WindowWidthSizeClass.Medium -> WindowWidth.MEDIUM
    else -> WindowWidth.EXPANDED
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
