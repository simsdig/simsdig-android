package com.android.feature.calendar.navigation

import java.time.LocalDate

object CalendarRoutes {
    const val CALENDAR_BASE = "calendar"
    const val DATE_ARG = "date"
    const val ENTRY_ID_ARG = "entryId"

    const val CALENDAR = "$CALENDAR_BASE?$DATE_ARG={$DATE_ARG}"

    const val ENTRY_FORM = "$CALENDAR_BASE/form?$ENTRY_ID_ARG={$ENTRY_ID_ARG}&$DATE_ARG={$DATE_ARG}"

    const val SAVED_DATE_KEY = "calendar_saved_date"

    const val SAVED_END_DATE_KEY = "calendar_saved_end_date"

    fun calendar(date: LocalDate?): String =
        if (date != null) "$CALENDAR_BASE?$DATE_ARG=$date" else CALENDAR_BASE

    fun entryForm(entryId: String?, date: LocalDate): String =
        "$CALENDAR_BASE/form?$DATE_ARG=$date" + if (entryId != null) "&$ENTRY_ID_ARG=$entryId" else ""

    fun parseDate(raw: String?): LocalDate? = raw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
