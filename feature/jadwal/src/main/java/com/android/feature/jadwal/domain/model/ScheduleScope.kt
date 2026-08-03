package com.android.feature.jadwal.domain.model

/**
 * Which slice of the school timetable a read is scoped to.
 *
 * Core has no "my schedule" endpoint — `GET api/schedules` returns every rombel unless the caller
 * narrows it — so the client resolves the scope itself, reproducing exactly what the server does
 * for `GET api/calendar` (`calendarService.query`): a Student is scoped to their class, otherwise a
 * Teacher to their own periods, otherwise (staff, admin, accounts with no role profile) the read is
 * left wide, which is what those users are meant to look up.
 */
sealed interface ScheduleScope {

    /** A student's rombel. */
    data class OfClass(val classId: String) : ScheduleScope

    /** Every period a teacher personally teaches, across all the classes they hold. */
    data class OfTeacher(val teacherId: String) : ScheduleScope

    /** No personal timetable to narrow to — the whole school's is the useful answer. */
    data object WholeSchool : ScheduleScope

    /** A student not yet placed in a rombel. Core answers them with nothing, and so do we. */
    data object Unassigned : ScheduleScope
}
