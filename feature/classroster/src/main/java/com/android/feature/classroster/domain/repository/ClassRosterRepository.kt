package com.android.feature.classroster.domain.repository

import com.android.core.common.Resource
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import kotlinx.coroutines.flow.Flow

interface ClassRosterRepository {

    fun getClasses(
        search: String? = null,
        academicYear: String? = null,
        grade: Int? = null,
    ): Flow<Resource<List<SchoolClass>>>

    fun getAcademicYears(): Flow<Resource<List<String>>>

    fun getClassDetail(classId: String): Flow<Resource<ClassDetail>>

    fun getAvailableStudents(classId: String, search: String? = null): Flow<Resource<List<AvailableStudent>>>

    fun assignStudents(classId: String, studentIds: List<String>): Flow<Resource<Unit>>

    fun moveStudents(classId: String, targetClassId: String, studentIds: List<String>): Flow<Resource<Int>>

    fun unassignStudents(
        classId: String,
        studentIds: List<String>,
        studentStatus: UnassignStudentStatus? = null,
    ): Flow<Resource<Unit>>
}
