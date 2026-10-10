package com.android.core.common.access

/**
 * Typed catalog of the `action:subject` permissions this app gates on. Names and ids mirror the
 * web permission catalog (`client/data/permissions.ts`) and iOS's `Access+Catalog.swift` so all
 * three platforms stay in lock-step. Add a member here rather than inlining raw strings.
 */
object AccessCatalog {
    // Letters — CR-553 collapsed the old five (create/view/process/view-all/view-user) down to
    // two independent permissions, then CR-584 retired `verify:letter` and folded the reviewer
    // duty into `manage:letter`. `manage` *is* a CASL wildcard action, so a holder of
    // `manage:letter` also satisfies `submit:letter` — but not the other way round.
    val submitLetter = Access("submit", "letter") // raise a letter and see your own
    /**
     * The single reviewer grant: see everyone's letters, approve/reject/ask for a revision, and
     * delete a letter outright. Deletion is permanent and takes the applicant's attachments and the
     * reviewer's result file with it (`DELETE /api/letters/{letterId}`, CR-583), which is why it
     * sits on `manage` rather than the retired `verify:letter`.
     */
    val manageLetter = Access("manage", "letter")

    // Attendance — action names match Core's post-AND-60 permission scheme (CR-504:
    // submit/read/manage attendance), not the old create/read/update one.
    val readAttendance = Access("read", "attendance") // view others' records
    val submitAttendance = Access("submit", "attendance") // self clock-in/out
    val manageAttendance = Access("manage", "attendance") // admin correction/manual entry (web-only)

    // Achievements — `access:achievement` is derived in Ability from submit/verify (CR-450).
    /**
     * Gates the Prestasi surface as a whole. The backend admits either role on
     * `GET`/`POST /api/achievements` ("Requires … either `submit:achievement` or
     * `verify:achievement`"), so the tile hinges on this derived pair rather than on
     * `submit`/`verify` separately.
     */
    val accessAchievement = Access("access", "achievement")
    val submitAchievement = Access("submit", "achievement") // raise an achievement you took part in
    val verifyAchievement = Access("verify", "achievement") // record for anyone, auto-approved

    // Extracurricular — `access:extracurricular` is derived in Ability from the student pair
    // or the advisor's (CR-560).
    /**
     * Gates the Ekstrakurikuler tile, the single door to both surfaces (student browse and the
     * advisor console). Derived in [Ability], since one tile leads to both.
     */
    val accessExtracurricular = Access("access", "extracurricular")

    /**
     * The student pair CR-560 introduced: browse published clubs, register, and see your own
     * registrations. Checked **literally** on the server (`checkPermission`, an `includes` test),
     * not through CASL — so `manage:all` does not satisfy the API itself.
     */
    val submitExtracurricular = Access("submit", "extracurricular")
    val ownExtracurricular = Access("own", "extracurricular") // the advisor's own clubs
    val manageExtracurricular = Access("manage", "extracurricular")

    // Class timetable (Jadwal Pelajaran) — no permission member on purpose. `read:schedule` was
    // retired server-side (migration `prune_scheduling_read_permissions` strips it from every role)
    // and `GET /api/schedules` is an authenticated read with no ability gate: timetables and lesson
    // hours are reference data anyone signed in may look up. Only `manage:schedule` survives, and
    // the app has no schedule-editing surface to gate on it.

    /**
     * Adds, changes and deletes Libur and Kegiatan in the school calendar (KB SG-A-17, SG-141).
     * Reading the calendar needs no grant, so the Kalender tile stays open to everybody.
     */
    val manageSchoolCalendar = Access("manage", "school-calendar")

    // Facility / room booking
    val createRoomBooking = Access("create", "room-booking")

    /** Gates CRUD on Sarpras (Lokasi/Tanah, Bangunan, Ruangan) — one permission for all three. */
    val manageFacility = Access("manage", "facility")

    // Courses (LMS) — `access:course` is derived in Ability from own/submit permissions
    val accessCourse = Access("access", "course")

    /**
     * Doing the coursework rather than setting it: turning in an assignment, sitting a quiz. Checked
     * with `canExactly` at the surfaces that are a *student* action — an admin holding `manage:all`
     * administers a course on the web without ever being one of its candidates, exactly as with
     * `take:exam`. The server agrees: `checkAbility(..., 'submit', 'coursework')` plus an
     * enrolled-member check on every quiz-attempt write.
     */
    val submitCoursework = Access("submit", "coursework")

    // Content / posts
    val ownPost = Access("own", "post")

    // Directory (Siswa / Guru / Tendik)
    val manageStudent = Access("manage", "student")
    val manageTeacher = Access("manage", "teacher")
    val manageStaff = Access("manage", "staff")

    /**
     * Account-level administration: `GET`/`PATCH /api/users/{userId}`, deactivation and admin
     * password reset. Deliberately separate from the three directory permissions — Core's seeder
     * grants the Operator role every permission *except* `manage:user` and `manage:role`, so an
     * operator browses and edits the directory while the account surface stays out of reach.
     */
    val manageUser = Access("manage", "user")

    /**
     * The CASL superuser grant. Not a gate for a screen — it is checked where the server behaves
     * *differently* for a superadmin: `stripKpsKipPipFields` silently drops `kpsPkh`, `kip`, `pip`
     * and the two PIP reasons from a `PATCH /api/users/{userId}` raised by anyone without it, so
     * the admin edit form renders that group read-only rather than letting an operator type into
     * fields the server will discard without a word.
     */
    val manageAll = Access("manage", "all")

    // Exam (CBT / Ujian) — student-only take flow
    val takeExam = Access("take", "exam")

    // Class / Rombel roster management — assign/move/unassign students between classes
    val manageClass = Access("manage", "class")
}
