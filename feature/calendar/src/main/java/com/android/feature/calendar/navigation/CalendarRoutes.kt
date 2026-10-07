package com.android.feature.calendar.navigation

import java.time.LocalDate

object CalendarRoutes {
    /** Base route the Home tile navigates to; [CALENDAR] also matches it with no date. */
    const val CALENDAR_BASE = "calendar"
    const val DATE_ARG = "date"
    const val ENTRY_ID_ARG = "entryId"

    /** The calendar, optionally opened on a date (`yyyy-MM-dd`), as a holiday push will. */
    const val CALENDAR = "$CALENDAR_BASE?$DATE_ARG={$DATE_ARG}"

    /** The add or edit form: [ENTRY_ID_ARG] to edit, [DATE_ARG] for a new entry's first day. */
    const val ENTRY_FORM = "$CALENDAR_BASE/form?$ENTRY_ID_ARG={$ENTRY_ID_ARG}&$DATE_ARG={$DATE_ARG}"

    /** Set on the calendar's back stack entry by the form after a save: the saved entry's first date. */
    const val SAVED_DATE_KEY = "calendar_saved_date"

    /** Set with [SAVED_DATE_KEY]: the saved entry's last date, so the calendar knows all its dates. */
    const val SAVED_END_DATE_KEY = "calendar_saved_end_date"

    /** The calendar opened on [date]'s month with it selected; with no date, on today. */
    fun calendar(date: LocalDate?): String =
        if (date != null) "$CALENDAR_BASE?$DATE_ARG=$date" else CALENDAR_BASE

    fun entryForm(entryId: String?, date: LocalDate): String =
        "$CALENDAR_BASE/form?$DATE_ARG=$date" + if (entryId != null) "&$ENTRY_ID_ARG=$entryId" else ""

    /** A route date back into a date; a missing or malformed one is null. */
    fun parseDate(raw: String?): LocalDate? = raw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
