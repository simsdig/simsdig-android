package com.android.feature.lms.domain.repository

import com.android.core.common.Resource
import com.android.feature.lms.domain.model.CourseLifecycleAction
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.ReportDownload
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.domain.model.TeacherCourseDetail
import kotlinx.coroutines.flow.Flow

interface TeacherLmsRepository {
    fun getCourses(): Flow<Resource<List<TeacherCourse>>>

    fun getCourseDetail(courseId: String): Flow<Resource<TeacherCourseDetail>>

    fun updateCourse(courseId: String, description: String?, coverImage: String?): Flow<Resource<TeacherCourseDetail>>

    fun performCourseAction(courseId: String, action: CourseLifecycleAction): Flow<Resource<TeacherCourseDetail>>

    fun getCourseMembers(courseId: String): Flow<Resource<List<CourseMember>>>

    fun getCourseProgress(courseId: String): Flow<Resource<CourseProgressReport>>

    fun getCourseGradebook(courseId: String): Flow<Resource<Gradebook>>

    fun exportProgress(courseId: String, format: String): Flow<Resource<ReportDownload>>

    fun exportGradebook(courseId: String, format: String): Flow<Resource<ReportDownload>>
}
