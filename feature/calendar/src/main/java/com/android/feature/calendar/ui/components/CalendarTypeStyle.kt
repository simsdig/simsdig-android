package com.android.feature.calendar.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Warning
import com.android.feature.calendar.domain.model.SchoolCalendarType

/** Single source of truth for the marker/pill accent of each calendar entry type. */
@Composable
fun markerColor(type: SchoolCalendarType): Color = when (type) {
    SchoolCalendarType.NATIONAL_HOLIDAY -> Error
    SchoolCalendarType.SCHOOL_HOLIDAY -> Warning
    SchoolCalendarType.EVENT -> Info
    SchoolCalendarType.OTHER -> Primary
}
