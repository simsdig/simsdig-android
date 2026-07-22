package com.android.feature.lms.domain.usecase

import com.android.core.common.Resource
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.domain.model.TeacherDashboard
import com.android.feature.lms.domain.repository.TeacherLmsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Derives dashboard KPIs from the same `counts` the course list already carries — no extra call. */
class GetTeacherDashboardUseCase(private val repository: TeacherLmsRepository) {

    operator fun invoke(): Flow<Resource<TeacherDashboard>> =
        repository.getCourses().map { resource ->
            when (resource) {
                is Resource.Success -> Resource.Success(aggregate(resource.data.orEmpty()))
                is Resource.Error -> Resource.Error(resource.message ?: "Gagal memuat ringkasan")
                is Resource.Loading -> Resource.Loading()
                is Resource.Idle -> Resource.Idle()
            }
        }

    private fun aggregate(courses: List<TeacherCourse>): TeacherDashboard = TeacherDashboard(
        totalClasses = courses.size,
        totalStudents = courses.sumOf { it.counts.students },
        totalMaterials = courses.sumOf { it.counts.materials },
        totalAssignments = courses.sumOf { it.counts.assignments },
        totalQuizzes = courses.sumOf { it.counts.quizzes },
        perClass = courses,
    )
}
