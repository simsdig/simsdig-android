package com.android.feature.lms.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.CourseTeacher
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.GradebookItem
import com.android.feature.lms.domain.model.GradebookItemKind
import com.android.feature.lms.domain.model.GradebookRow
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.MemberRef
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.domain.model.StudentProgress
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.domain.model.TeacherCourseCounts
import com.android.feature.lms.domain.model.TeacherCourseDetail
import com.android.feature.lms.domain.model.TeacherDashboard
import com.android.feature.lms.domain.model.Topic
import com.android.feature.lms.ui.assignmentdetail.AssignmentDetailUiState
import com.android.feature.lms.ui.assignmentdetail.SubmissionWorkSection
import com.android.feature.lms.ui.components.CourseGridShimmer
import com.android.feature.lms.ui.coursedetail.CourseDetailContent
import com.android.feature.lms.ui.coursedetail.CourseDetailUiState
import com.android.feature.lms.ui.coursedetail.CourseTab
import com.android.feature.lms.ui.coursedetail.TabData as CourseTabData
import com.android.feature.lms.ui.courses.CoursesContent
import com.android.feature.lms.ui.courses.CoursesUiState
import com.android.feature.lms.ui.materialdetail.MaterialDetailContent
import com.android.feature.lms.ui.materialdetail.MaterialDetailUiState
import com.android.feature.lms.ui.quizdetail.QuizDetailContent
import com.android.feature.lms.ui.quizdetail.QuizDetailUiState
import com.android.feature.lms.ui.teacher.coursedetail.TabData as TeacherTabData
import com.android.feature.lms.ui.teacher.coursedetail.TeacherCourseDetailContent
import com.android.feature.lms.ui.teacher.coursedetail.TeacherCourseDetailUiState
import com.android.feature.lms.ui.teacher.coursedetail.TeacherCourseTab
import com.android.feature.lms.ui.teacher.coursesettings.TeacherCourseSettingsContent
import com.android.feature.lms.ui.teacher.coursesettings.TeacherCourseSettingsUiState
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesContent
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesUiState
import com.android.feature.lms.ui.teacher.dashboard.TeacherDashboardContent
import com.android.feature.lms.ui.teacher.dashboard.TeacherDashboardUiState

// =====================================================================================
// SG-35 — every LMS surface at phone, upright-tablet and landscape-tablet width.
//
// The compact preview in each group must look exactly as the screen does on a phone today;
// the medium and expanded ones are what the tablet pass changed. Read them as pairs:
//
// - the two course grids and the shimmer must show the SAME column count at each width
//   (2 / 4 / 6), or the skeleton reflows the moment real cards arrive;
// - the detail screens must bound their body and leave the cover photo full-bleed;
// - every tab pill, search row and card list must share one left edge on a tablet.
//
// Covers are deliberately left blank so the branded default banner renders — Coil fetches
// nothing in a preview. Attachment lists are left empty and the material is TEXT: those
// paths resolve a presigned URL through Koin, which a @Preview has no graph for. There is
// no preview of the whole Tugas screen for the same kind of reason — AssignmentDetailContent
// owns a document-picker launcher, and a @Preview has no ActivityResultRegistryOwner; its
// submission editor is previewed on its own below instead.
// =====================================================================================

private fun course(
    id: String,
    subject: String,
    className: String,
    completed: Int = 0,
    total: Int = 0,
) = Course(
    id = id,
    name = subject,
    subject = subject,
    className = className,
    teacherName = "Sri Wahyuni, S.Pd.",
    materialCount = 6,
    assignmentCount = 3,
    grade = 12,
    status = "ACTIVE",
    academicYear = "2026/2027",
    progressCompleted = completed,
    progressTotal = total,
)

private val studentCourses = listOf(
    course("c1", "Matematika Peminatan", "XII IPA 1", completed = 9, total = 12),
    course("c2", "Bahasa Indonesia", "XII IPA 1", completed = 4, total = 12),
    course("c3", "Fisika", "XII IPA 1", completed = 1, total = 12),
    course("c4", "Kimia", "XII IPA 1"),
    course("c5", "Sejarah Indonesia", "XII IPA 1", completed = 11, total = 12),
    course("c6", "Pendidikan Pancasila dan Kewarganegaraan", "XII IPA 1", completed = 6, total = 12),
    course("c7", "Bahasa Inggris", "XII IPA 1", completed = 8, total = 12),
    course("c8", "Biologi", "XII IPA 1", completed = 2, total = 12),
)

@AdaptivePreviews
@Composable
private fun CoursesContentPreview() {
    CoreAppTheme(darkTheme = false) {
        CoursesContent(
            uiState = CoursesUiState(courses = studentCourses),
            onOpenCourse = {},
            onQueryChange = {},
            onSortChange = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The skeleton the grid above is replaced by — same column count at every width, or it jumps. */
@AdaptivePreviews
@Composable
private fun CourseGridShimmerPreview() {
    CoreAppTheme(darkTheme = false) {
        CourseGridShimmer(modifier = Modifier.fillMaxSize(), count = 8)
    }
}

@AdaptivePreviews
@Composable
private fun CoursesEmptyPreview() {
    CoreAppTheme(darkTheme = false) {
        CoursesContent(
            uiState = CoursesUiState(courses = emptyList()),
            onOpenCourse = {},
            onQueryChange = {},
            onSortChange = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---- Student course detail -----------------------------------------------------------

private val courseDetail = CourseDetail(
    id = "c1",
    name = "Matematika Peminatan",
    subject = "Matematika Peminatan",
    className = "XII IPA 1",
    teacherName = "Sri Wahyuni, S.Pd.",
    description = "Kelas pengayaan untuk persiapan ujian akhir: turunan, integral dan " +
        "limit, dengan latihan mingguan dan dua kuis per bab.",
    studentCount = 32,
    status = "ACTIVE",
    academicYear = "2026/2027",
    progressCompleted = 9,
    progressTotal = 12,
)

private val topics = listOf(
    Topic(id = "t1", title = "Bab 1 — Limit Fungsi", order = 1),
    Topic(id = "t2", title = "Bab 2 — Turunan", order = 2),
)

private val materials = listOf(
    Material(id = "m1", title = "Pengertian limit", type = MaterialType.TEXT, topicId = "t1", order = 1, isCompleted = true),
    Material(id = "m2", title = "Limit fungsi trigonometri", type = MaterialType.PDF, topicId = "t1", order = 2, isCompleted = true),
    Material(id = "m3", title = "Aturan rantai", type = MaterialType.VIDEO, topicId = "t2", order = 1, isCompleted = false),
)

private val assignments = listOf(
    Assignment(
        id = "a1",
        title = "Latihan limit nomor 1-10",
        dueDate = "2027-01-20T23:59:00Z",
        points = 100,
        status = SubmissionStatus.SUBMITTED,
        topicId = "t1",
        order = 3,
    ),
    Assignment(
        id = "a2",
        title = "Turunan fungsi aljabar",
        dueDate = null,
        points = 100,
        status = SubmissionStatus.NOT_SUBMITTED,
        topicId = "t2",
        order = 2,
    ),
)

private fun quiz(id: String, title: String, topicId: String?, order: Int) = Quiz(
    id = id,
    courseId = "c1",
    topicId = topicId,
    title = title,
    descriptionHtml = "<p>Kerjakan seluruh soal. Setiap soal bernilai 10 poin, dan " +
        "jawaban tidak dapat diubah setelah dikumpulkan.</p>",
    status = QuizStatus.PUBLISHED,
    openAt = null,
    dueAt = "2027-01-25T23:59:00Z",
    isLocked = false,
    durationMinutes = 30,
    maxAttempts = 2,
    showResults = true,
    showPoints = true,
    passingScore = 70,
    order = order,
    questionCount = 10,
    totalPoints = 100,
    myAttemptCount = 1,
    myLastAttempt = null,
)

private val quizzes = listOf(quiz("q1", "Ulangan Harian 1 — Limit", "t1", 4))

private val courseDetailUiState = CourseDetailUiState(
    course = courseDetail,
    topics = CourseTabData(items = topics, loaded = true),
    materials = CourseTabData(items = materials, loaded = true),
    assignments = CourseTabData(items = assignments, loaded = true),
    quizzes = CourseTabData(items = quizzes, loaded = true),
)

@AdaptivePreviews
@Composable
private fun CourseDetailOverviewPreview() {
    CoreAppTheme(darkTheme = false) {
        CourseDetailContent(
            uiState = courseDetailUiState.copy(selectedTab = CourseTab.OVERVIEW),
            onBack = {},
            onSelectTab = {},
            onOpenMaterial = {},
            onOpenAssignment = {},
            onOpenQuiz = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@AdaptivePreviews
@Composable
private fun CourseDetailClassworkPreview() {
    CoreAppTheme(darkTheme = false) {
        CourseDetailContent(
            uiState = courseDetailUiState.copy(selectedTab = CourseTab.CLASSWORK),
            onBack = {},
            onSelectTab = {},
            onOpenMaterial = {},
            onOpenAssignment = {},
            onOpenQuiz = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---- Material detail ----------------------------------------------------------------

@AdaptivePreviews
@Composable
private fun MaterialDetailContentPreview() {
    val material = MaterialDetail(
        id = "m1",
        title = "Pengertian limit fungsi",
        type = MaterialType.TEXT,
        contentHtml = "<p>Limit menggambarkan nilai yang didekati sebuah fungsi ketika " +
            "variabelnya mendekati suatu titik, tanpa harus pernah mencapainya. Gagasan ini " +
            "yang kemudian dipakai untuk mendefinisikan turunan dan integral.</p>" +
            "<p>Perhatikan bahwa limit sebuah fungsi di suatu titik bisa ada meskipun " +
            "fungsinya sendiri tidak terdefinisi di titik tersebut. Justru kasus seperti " +
            "inilah yang paling sering muncul pada soal ujian.</p>" +
            "<ul><li>Limit kiri dan limit kanan harus sama.</li>" +
            "<li>Bentuk tak tentu 0/0 diselesaikan dengan pemfaktoran.</li></ul>",
        fileUrl = "",
        fileName = "",
        linkUrl = "",
        attachments = emptyList(),
        isCompleted = false,
        authorName = "Sri Wahyuni, S.Pd.",
        createdAt = "2026-11-03T02:00:00Z",
    )
    CoreAppTheme(darkTheme = false) {
        MaterialDetailContent(
            uiState = MaterialDetailUiState(material = material),
            onBack = {},
            onRefresh = {},
            onMarkComplete = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---- Quiz detail ---------------------------------------------------------------------

@AdaptivePreviews
@Composable
private fun QuizDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        QuizDetailContent(
            uiState = QuizDetailUiState(
                quiz = quiz("q1", "Ulangan Harian 1 — Limit", "t1", 1),
                attempts = listOf(
                    QuizAttemptSummary(
                        id = "at1",
                        quizId = "q1",
                        attemptNumber = 1,
                        status = QuizAttemptStatus.GRADED,
                        startedAt = "2026-11-10T02:00:00Z",
                        submittedAt = "2026-11-10T02:22:00Z",
                        totalScore = 84,
                    ),
                ),
                attemptsLoaded = true,
            ),
            onBack = {},
            onStart = {},
            onOpenAttempt = {},
            onRetry = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---- Submission editor ---------------------------------------------------------------

/**
 * The "Pekerjaan Saya" editor as `AssignmentDetailContent` lays it out — same scrolling column at
 * the same reading measure, so the bound this ticket put on the Tugas screen is visible even though
 * the screen itself cannot be previewed (its file picker needs an Activity).
 */
@AdaptivePreviews
@Composable
private fun SubmissionWorkSectionPreview() {
    val uiState = AssignmentDetailUiState(
        assignment = AssignmentDetail(
            id = "a2",
            title = "Turunan fungsi aljabar",
            instructionsHtml = "<p>Kerjakan nomor 1-10.</p>",
            dueDate = "2027-01-25T23:59:00Z",
            points = 100,
            allowLate = true,
            attachments = emptyList(),
            submission = Submission(
                id = "s1",
                status = SubmissionStatus.DRAFT,
                grade = null,
                submittedAt = null,
                textContent = null,
            ),
        ),
        answerDraft = "Untuk nomor 1, turunan pertama dari f(x) = 3x^2 + 2x adalah " +
            "f'(x) = 6x + 2, sehingga gradien garis singgungnya di x = 1 bernilai 8.",
    )
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .readingWidth(),
        ) {
            SubmissionWorkSection(
                uiState = uiState,
                onAnswerChange = {},
                onPickFile = {},
                onAddLink = {},
                onRemoveAttachment = {},
                onSubmit = {},
                onUnsubmit = {},
            )
        }
    }
}

// ---- Teacher: course grid ------------------------------------------------------------

private fun teacherCourse(id: String, subject: String, className: String) = TeacherCourse(
    id = id,
    title = subject,
    subjectName = subject,
    subjectCode = "MAT",
    className = className,
    grade = 12,
    academicYear = "2026/2027",
    status = "ACTIVE",
    ownerName = "Sri Wahyuni, S.Pd.",
    isOwned = true,
    counts = TeacherCourseCounts(students = 32, materials = 6, quizzes = 2, assignments = 3),
)

private val teacherCourses = listOf(
    teacherCourse("c1", "Matematika Peminatan", "XII IPA 1"),
    teacherCourse("c2", "Matematika Peminatan", "XII IPA 2"),
    teacherCourse("c3", "Matematika Wajib", "XI IPS 1"),
    teacherCourse("c4", "Matematika Wajib", "XI IPS 2"),
    teacherCourse("c5", "Matematika Wajib", "X-3"),
    teacherCourse("c6", "Matematika Wajib", "X-4"),
    teacherCourse("c7", "Matematika Wajib", "X-5"),
)

@AdaptivePreviews
@Composable
private fun TeacherCoursesContentPreview() {
    CoreAppTheme(darkTheme = false) {
        TeacherCoursesContent(
            uiState = TeacherCoursesUiState(courses = teacherCourses),
            onOpenCourse = {},
            onOpenDashboard = {},
            onQueryChange = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---- Teacher: course detail ----------------------------------------------------------

private val teacherCourseDetail = TeacherCourseDetail(
    course = teacherCourse("c1", "Matematika Peminatan", "XII IPA 1"),
    description = "Kelas pengayaan untuk persiapan ujian akhir: turunan, integral dan limit.",
    teachers = listOf(
        CourseTeacher(teacherId = "t1", name = "Sri Wahyuni, S.Pd.", isOwner = true),
        CourseTeacher(teacherId = "t2", name = "Bagus Hermawan, M.Pd."),
    ),
)

private val members = List(8) { index ->
    CourseMember(
        id = "member-$index",
        name = listOf(
            "Ahmad Fauzan Nugroho", "Bella Safitri", "Citra Ayu Lestari", "Dimas Prasetyo",
            "Endah Wulandari", "Fajar Ramadhan", "Gita Puspita Sari", "Hendra Wijaya",
        )[index],
        nisn = "00${index}12345",
        rombel = "XII IPA 1",
    )
}

private val gradebook = Gradebook(
    items = listOf(
        GradebookItem(id = "g1", kind = GradebookItemKind.QUIZ, title = "Ulangan Harian 1"),
        GradebookItem(id = "g2", kind = GradebookItemKind.ASSIGNMENT, title = "Latihan limit nomor 1-10"),
    ),
    rows = members.mapIndexed { index, member ->
        GradebookRow(
            student = MemberRef(id = member.id, name = member.name, nisn = member.nisn),
            scores = mapOf("g1" to (55 + index * 5), "g2" to (index % 3).takeIf { it != 0 }?.let { 70 + index * 3 }),
            average = (60 + index * 4).toDouble(),
        )
    },
)

private val progressReport = CourseProgressReport(
    totals = ProgressTotals(materials = 6, quizzes = 2, assignments = 3),
    rows = members.mapIndexed { index, member ->
        StudentProgress(
            student = MemberRef(id = member.id, name = member.name, nisn = member.nisn),
            materialsCompleted = index,
            quizzesCompleted = index % 3,
            assignmentsSubmitted = index % 4,
            progress = (index * 13) % 101,
        )
    },
)

private val teacherDetailUiState = TeacherCourseDetailUiState(
    course = teacherCourseDetail,
    members = TeacherTabData(data = members, loaded = true),
    progress = TeacherTabData(data = progressReport, loaded = true),
    gradebook = TeacherTabData(data = gradebook, loaded = true),
    topics = TeacherTabData(data = topics, loaded = true),
    materials = TeacherTabData(data = materials, loaded = true),
    assignments = TeacherTabData(data = assignments, loaded = true),
    quizzes = TeacherTabData(data = quizzes, loaded = true),
)

@Composable
private fun TeacherCourseDetailPreview(tab: TeacherCourseTab) {
    CoreAppTheme(darkTheme = false) {
        TeacherCourseDetailContent(
            uiState = teacherDetailUiState.copy(selectedTab = tab),
            onBack = {},
            onOpenSettings = {},
            onSelectTab = {},
            onRefresh = {},
            onRequestExport = {},
            onDismissExportSheet = {},
            onExportAs = {},
            onReorderSection = { _, _ -> },
            onReorderSections = {},
            onMoveClasswork = { _, _, _, _ -> },
            onRequestMoveToTopic = { _, _ -> },
            onConfirmMoveToTopic = { _, _ -> },
            onDismissMoveSheet = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@AdaptivePreviews
@Composable
private fun TeacherCourseDetailSummaryPreview() = TeacherCourseDetailPreview(TeacherCourseTab.SUMMARY)

@AdaptivePreviews
@Composable
private fun TeacherCourseDetailMembersPreview() = TeacherCourseDetailPreview(TeacherCourseTab.MEMBERS)

/** Carries the "Pindah ke topik lain" row action — the final answer to cross-topic reordering. */
@AdaptivePreviews
@Composable
private fun TeacherCourseDetailMaterialsPreview() = TeacherCourseDetailPreview(TeacherCourseTab.MATERIALS)

@AdaptivePreviews
@Composable
private fun TeacherCourseDetailGradesPreview() = TeacherCourseDetailPreview(TeacherCourseTab.GRADES)

// ---- Teacher: dashboard and settings -------------------------------------------------

@AdaptivePreviews
@Composable
private fun TeacherDashboardContentPreview() {
    CoreAppTheme(darkTheme = false) {
        TeacherDashboardContent(
            uiState = TeacherDashboardUiState(
                dashboard = TeacherDashboard(
                    totalClasses = teacherCourses.size,
                    totalStudents = 224,
                    totalMaterials = 42,
                    totalAssignments = 21,
                    totalQuizzes = 14,
                    perClass = teacherCourses,
                ),
            ),
            onBack = {},
            onOpenCourse = {},
            onRefresh = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@AdaptivePreviews
@Composable
private fun TeacherCourseSettingsContentPreview() {
    CoreAppTheme(darkTheme = false) {
        TeacherCourseSettingsContent(
            uiState = TeacherCourseSettingsUiState(
                course = teacherCourseDetail,
                descriptionInput = teacherCourseDetail.description,
            ),
            onBack = {},
            onRetry = {},
            onPickCover = {},
            onDescriptionChange = {},
            onSave = {},
            onRequestArchiveConfirm = {},
            onDismissArchiveConfirm = {},
            onConfirmArchiveToggle = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

