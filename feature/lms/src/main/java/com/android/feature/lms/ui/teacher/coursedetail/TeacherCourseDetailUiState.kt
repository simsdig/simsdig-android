package com.android.feature.lms.ui.teacher.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.ReportKind
import com.android.feature.lms.domain.model.TeacherCourseDetail
import com.android.feature.lms.domain.model.Topic
import com.android.feature.lms.ui.coursedetail.ClassworkItem
import com.android.feature.lms.ui.coursedetail.ClassworkSection
import com.android.feature.lms.ui.coursedetail.buildClassworkSections

enum class TeacherCourseTab(val label: String) {
    SUMMARY("Detail"),
    MEMBERS("Anggota"),
    MATERIALS("Pembelajaran"),
    GRADES("Nilai"),
}

data class TabData<T>(
    val isLoading: Boolean = false,
    val data: T? = null,
    val error: String? = null,
    val loaded: Boolean = false,
)

/** The item + its current section, while the "Pindah ke topik lain" sheet is open for it. */
data class MoveClassworkTarget(val item: ClassworkItem, val from: ClassworkSection)

data class TeacherCourseDetailUiState(
    val isLoadingHeader: Boolean = false,
    val headerError: String? = null,
    val course: TeacherCourseDetail? = null,
    val selectedTab: TeacherCourseTab = TeacherCourseTab.SUMMARY,
    val isRefreshing: Boolean = false,
    val members: TabData<List<CourseMember>> = TabData(),
    val progress: TabData<CourseProgressReport> = TabData(),
    val gradebook: TabData<Gradebook> = TabData(),
    val topics: TabData<List<Topic>> = TabData(),
    val materials: TabData<List<Material>> = TabData(),
    val assignments: TabData<List<Assignment>> = TabData(),
    val quizzes: TabData<List<Quiz>> = TabData(),
    val isExporting: Boolean = false,
    val exportSheetFor: ReportKind? = null,
    val moveSheetTarget: MoveClassworkTarget? = null,
) {
    /** Materi + Tugas + Kuis merged into topic-grouped sections — the Pembelajaran tab's content. */
    val classworkSections: List<ClassworkSection>
        get() = buildClassworkSections(
            topics.data.orEmpty(),
            materials.data.orEmpty(),
            assignments.data.orEmpty(),
            quizzes.data.orEmpty(),
        )

    val isClassworkLoading: Boolean
        get() = (topics.isLoading && !topics.loaded) ||
            (materials.isLoading && !materials.loaded) ||
            (assignments.isLoading && !assignments.loaded) ||
            (quizzes.isLoading && !quizzes.loaded)

    val classworkError: String?
        get() = if (classworkSections.isEmpty()) {
            topics.error ?: materials.error ?: assignments.error ?: quizzes.error
        } else {
            null
        }

    /** Drag-reorder is teacher-only, gated the same way iOS's `canManageCourse` is (owner/co-teacher). */
    val canReorderClasswork: Boolean
        get() = course?.course?.let { it.isOwned || it.isCoTeacher } ?: false
}

sealed interface TeacherCourseDetailEffect {
    data class SaveReport(val report: com.android.feature.lms.domain.model.ReportDownload) : TeacherCourseDetailEffect
    data class ShowToast(val message: String) : TeacherCourseDetailEffect
    data object NavigateBack : TeacherCourseDetailEffect
}
