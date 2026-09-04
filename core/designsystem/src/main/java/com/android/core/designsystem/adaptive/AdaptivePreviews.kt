package com.android.core.designsystem.adaptive

import androidx.compose.ui.tooling.preview.Preview

/**
 * One preview per [WindowWidth] bucket, so a component or a `*Content` is seen at phone width and
 * at both tablet widths in one go:
 *
 * - **compact**, 412 x 915dp: a Pixel 7-class phone in portrait. This one must look exactly as
 *   the component does today.
 * - **medium**, 800 x 1280dp: a Pixel Tablet held upright.
 * - **expanded**, 1280 x 800dp: the same tablet on its side, the width SG-32's acceptance
 *   criteria name.
 *
 * Written as `device` specs rather than `widthDp`, so `LocalConfiguration` - and with it
 * [rememberWindowWidth] and [adaptiveColumns] - sees the width as well as the canvas does.
 * ```
 * @AdaptivePreviews
 * @Composable
 * private fun CoursesContentPreview() {
 *     CoreAppTheme(darkTheme = false) { CoursesContent(uiState = ..., onOpenCourse = {}) }
 * }
 * ```
 */
@Preview(
    name = "compact 412dp",
    group = "window width",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Preview(
    name = "medium 800dp",
    group = "window width",
    device = "spec:width=800dp,height=1280dp,dpi=240",
    showBackground = true,
)
@Preview(
    name = "expanded 1280dp",
    group = "window width",
    device = "spec:width=1280dp,height=800dp,dpi=240",
    showBackground = true,
)
annotation class AdaptivePreviews
