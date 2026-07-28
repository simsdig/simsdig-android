package com.android.core.common.access

/**
 * Typed catalog of the `action:subject` permissions this app gates on. Names and ids mirror the
 * web permission catalog (`client/data/permissions.ts`) and iOS's `Access+Catalog.swift` so all
 * three platforms stay in lock-step. Add a member here rather than inlining raw strings.
 */
object AccessCatalog {
    // Letters
    val viewLetters = Access("view", "letter") // own letters
    val viewAllLetters = Access("view", "all-letters")
    val createLetter = Access("create", "letter")
    val processLetter = Access("process", "letter")

    // Attendance — action names match Core's post-AND-60 permission scheme (CR-504:
    // submit/read/manage attendance), not the old create/read/update one.
    val readAttendance = Access("read", "attendance") // view others' records
    val submitAttendance = Access("submit", "attendance") // self clock-in/out
    val manageAttendance = Access("manage", "attendance") // admin correction/manual entry (web-only)

    // Class timetable (Jadwal Pelajaran)
    val readSchedule = Access("read", "schedule")

    // Achievements
    val verifyAchievement = Access("verify", "achievement")

    // Extracurricular
    val manageExtracurricular = Access("manage", "extracurricular")

    // Facility / room booking
    val createRoomBooking = Access("create", "room-booking")

    /** Gates CRUD on Sarpras (Lokasi/Tanah, Bangunan, Ruangan) — one permission for all three. */
    val manageFacility = Access("manage", "facility")

    // Courses (LMS) — `access:course` is derived in Ability from own/submit permissions
    val accessCourse = Access("access", "course")

    // Content / posts
    val ownPost = Access("own", "post")

    // Alumni
    val viewAlumni = Access("view", "alumni")

    // Directory (Siswa / Guru / Tendik)
    val manageStudent = Access("manage", "student")
    val manageTeacher = Access("manage", "teacher")
    val manageStaff = Access("manage", "staff")

    // Exam (CBT / Ujian) — student-only take flow
    val takeExam = Access("take", "exam")

    // Class / Rombel roster management — assign/move/unassign students between classes
    val manageClass = Access("manage", "class")
}
