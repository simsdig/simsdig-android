package com.android.feature.lms.ui.components

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.adaptiveColumns

/**
 * Column count for the course grid — the student's "Kelas Saya", the teacher's, and
 * [CourseGridShimmer], which stands in for both while they load.
 *
 * One function for all three call sites on purpose: the skeleton has to lay out on the same number
 * of columns as the real grid at every width, or the moment the courses arrive the placeholders
 * visibly reflow. Three separate `adaptiveColumns(compact = 2)` calls would agree today and drift
 * the first time one of them is tuned.
 *
 * The defaults ([adaptiveColumns] doubles then triples `compact`) are what this grid wants, because
 * they keep the card roughly the width it has on a phone rather than stretching it:
 *
 * | Window                | Columns | Card width                        |
 * |-----------------------|---------|-----------------------------------|
 * | 412dp phone           | 2       | (412 - 32 - 12) / 2 = 184dp       |
 * | 800dp tablet upright  | 4       | (800 - 32 - 36) / 4 = 183dp       |
 * | 1280dp tablet on side | 6       | (1280 - 32 - 60) / 6 = 198dp      |
 *
 * (32dp of `contentPadding`, 12dp between columns.) That matters more here than on most grids: both
 * cards are a fixed 220dp tall, so a card that grows wider does not grow taller with it — two
 * columns on a 1280dp tablet is a 610 x 220 letterbox.
 */
@Composable
internal fun courseGridColumns(): Int = adaptiveColumns(compact = 2)
