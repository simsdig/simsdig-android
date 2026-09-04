package com.android.core.designsystem.components

import androidx.compose.ui.unit.dp

object Dimens {
    val CONTENT_HORIZONTAL_PADDING = 20.dp
    val CONTENT_VERTICAL_PADDING = 16.dp
    val SECTION_SPACING = 16.dp
    val HEADER_SPACING = 24.dp
    val ICON_SIZE = 18.dp
    val ICON_CONTAINER_SIZE = 40.dp
    val ICON_CONTAINER_RADIUS = 10.dp
    val FIELD_VERTICAL_PADDING = 14.dp
    val SECTION_HEADER_PADDING = 16.dp
    val CARD_CORNER_RADIUS = 16.dp
    val INPUT_CORNER_RADIUS = 12.dp
    val AVATAR_SIZE = 100.dp
    val AVATAR_BORDER = 3.dp

    /**
     * Widest a form, a settings list or a single column of cards should get; wider than this a
     * 48dp-tall field turns into a ribbon and the eye has to travel to find its label. Applied
     * with [com.android.core.designsystem.adaptive.contentWidth], which also centres the column.
     * Wider than any phone in portrait, so it never bites at phone width.
     */
    val MAX_CONTENT_WIDTH = 640.dp

    /**
     * Widest a body of prose should get (an announcement, an assignment description, a letter);
     * applied with [com.android.core.designsystem.adaptive.readingWidth]. Set by the shared
     * SG-31 contract at 720dp, a little wider than [MAX_CONTENT_WIDTH], so an article and its
     * inline images or attachment cards fit one column at about 90 characters of 14sp body text.
     */
    val MAX_READING_WIDTH = 720.dp
}
