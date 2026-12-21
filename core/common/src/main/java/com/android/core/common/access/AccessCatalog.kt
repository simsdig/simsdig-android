package com.android.core.common.access

object AccessCatalog {
    // `manage:letter` satisfies `submit:letter` through the CASL wildcard, not the other way round (CR-553, CR-584).
    val submitLetter = Access("submit", "letter") // raise a letter and see your own
    /** The single reviewer grant. Deletion is permanent and takes the attachments and result file with it (CR-583). */
    val manageLetter = Access("manage", "letter")

    val readAttendance = Access("read", "attendance") // view others' records
    val submitAttendance = Access("submit", "attendance") // self clock-in/out
    val manageAttendance = Access("manage", "attendance") // admin correction/manual entry (web-only)

    val accessAchievement = Access("access", "achievement")
    val submitAchievement = Access("submit", "achievement") // raise an achievement you took part in
    val verifyAchievement = Access("verify", "achievement") // record for anyone, auto-approved

    val accessViolation = Access("access", "violation")
    /** Sees every reporter's reports and decides them; approval is what adds points to a student. */
    val manageViolation = Access("manage", "violation")

    val accessExtracurricular = Access("access", "extracurricular")

    /** Checked literally on the server (`includes`), not through CASL: `manage:all` does not satisfy the API itself (CR-560). */
    val submitExtracurricular = Access("submit", "extracurricular")
    val ownExtracurricular = Access("own", "extracurricular") // the advisor's own clubs
    val manageExtracurricular = Access("manage", "extracurricular")

    val manageSchoolCalendar = Access("manage", "school-calendar")

    val createRoomBooking = Access("create", "room-booking")

    val manageFacility = Access("manage", "facility")

    val accessCourse = Access("access", "course")

    val submitCoursework = Access("submit", "coursework")

    val ownPost = Access("own", "post")

    val manageStudent = Access("manage", "student")
    val manageTeacher = Access("manage", "teacher")
    val manageStaff = Access("manage", "staff")

    val manageUser = Access("manage", "user")

    val manageAll = Access("manage", "all")

    val takeExam = Access("take", "exam")

    /** Reading the rombel list; `manage:class` satisfies it through the CASL wildcard. */
    val readClass = Access("read", "class")
    val manageClass = Access("manage", "class")
}
