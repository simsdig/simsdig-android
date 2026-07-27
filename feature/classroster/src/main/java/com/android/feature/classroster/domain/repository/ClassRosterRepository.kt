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

    /** Distinct academic years that have classes, newest first. */
    fun getAcademicYears(): Flow<Resource<List<String>>>

    fun getClassDetail(classId: String): Flow<Resource<ClassDetail>>

    /** Students eligible to be assigned to [classId]. */
    fun getAvailableStudents(classId: String, search: String? = null): Flow<Resource<List<AvailableStudent>>>

    /** Side effect: assigned students are auto-enrolled into the class's ACTIVE/DRAFT courses. */
    fun assignStudents(classId: String, studentIds: List<String>): Flow<Resource<Unit>>

    /** Side effect: moved students swap course enrollment between the source and target rombel. */
    fun moveStudents(classId: String, targetClassId: String, studentIds: List<String>): Flow<Resource<Int>>

    /** Side effect: unassigned students are removed from the class's ACTIVE/DRAFT courses. */
    fun unassignStudents(
        classId: String,
        studentIds: List<String>,
        studentStatus: UnassignStudentStatus? = null,
    ): Flow<Resource<Unit>>
}
