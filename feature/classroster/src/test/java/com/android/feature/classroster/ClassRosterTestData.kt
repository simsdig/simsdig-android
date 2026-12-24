package com.android.feature.classroster

import com.android.core.common.Resource
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.EnrollmentStatus
import com.android.feature.classroster.domain.model.EnrollmentType
import com.android.feature.classroster.domain.model.RosterStudent
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import com.android.feature.classroster.domain.repository.ClassRosterRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Collects everything a flow emits for the rest of the test.
 *
 * Both the background scope and the unconfined dispatcher are load-bearing: a plain `launch` would
 * keep `runTest` waiting forever on a flow that never completes, and a confined collector starts
 * too late to see the first effect, leaving the list silently empty.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

fun schoolClass(
    id: String,
    name: String = "Kelas $id",
    grade: Int = 10,
    academicYear: String = "2026/2027",
    homeRoomTeacherName: String? = "Ibu Sari",
    studentsCount: Int = 0,
    subjectsCount: Int = 0,
) = SchoolClass(
    id = id,
    name = name,
    grade = grade,
    academicYear = academicYear,
    homeRoomTeacherName = homeRoomTeacherName,
    studentsCount = studentsCount,
    subjectsCount = subjectsCount,
)

fun rosterStudent(
    id: String,
    name: String = "Siswa $id",
    nisn: String = "005$id",
    nipd: String = "12$id",
    enrollmentType: EnrollmentType = EnrollmentType.PROMOTED,
    enrollmentStatus: EnrollmentStatus = EnrollmentStatus.ACTIVE,
) = RosterStudent(
    id = id,
    name = name,
    nisn = nisn,
    nipd = nipd,
    enrollmentType = enrollmentType,
    enrollmentStatus = enrollmentStatus,
)

fun classDetail(
    id: String = "class-1",
    name: String = "X IPA 1",
    grade: Int = 10,
    academicYear: String = "2026/2027",
    homeRoomTeacherName: String? = "Ibu Sari",
    students: List<RosterStudent> = emptyList(),
) = ClassDetail(
    id = id,
    name = name,
    grade = grade,
    academicYear = academicYear,
    homeRoomTeacherName = homeRoomTeacherName,
    students = students,
)

fun availableStudent(
    id: String,
    name: String = "Siswa $id",
    nisn: String = "005$id",
    nipd: String = "12$id",
) = AvailableStudent(id = id, name = name, nisn = nisn, nipd = nipd)

/**
 * Records every call and answers from a settable lambda, so a test states the server's reply and
 * then asserts what the ViewModel asked for — including the arguments, which is where a stale
 * selection would show up.
 */
class FakeClassRosterRepository : ClassRosterRepository {

    data class ClassesCall(val search: String?, val academicYear: String?, val grade: Int?)

    data class AvailableStudentsCall(val classId: String, val search: String?)

    data class AssignCall(val classId: String, val studentIds: List<String>)

    data class MoveCall(val classId: String, val targetClassId: String, val studentIds: List<String>)

    data class UnassignCall(
        val classId: String,
        val studentIds: List<String>,
        val studentStatus: UnassignStudentStatus?,
    )

    val classesCalls = mutableListOf<ClassesCall>()
    val detailCalls = mutableListOf<String>()
    val availableStudentsCalls = mutableListOf<AvailableStudentsCall>()
    val assignCalls = mutableListOf<AssignCall>()
    val moveCalls = mutableListOf<MoveCall>()
    val unassignCalls = mutableListOf<UnassignCall>()
    var academicYearsCalls = 0
        private set

    var classesAnswer: () -> Resource<List<SchoolClass>> = { Resource.Success(emptyList()) }
    var academicYearsAnswer: () -> Resource<List<String>> = { Resource.Success(emptyList()) }
    var detailAnswer: () -> Resource<ClassDetail> = { Resource.Success(classDetail()) }
    var availableStudentsAnswer: suspend (search: String?) -> Resource<List<AvailableStudent>> =
        { Resource.Success(emptyList()) }
    var assignAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }
    var moveAnswer: () -> Resource<Int> = { Resource.Success(0) }
    var unassignAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    override fun getClasses(
        search: String?,
        academicYear: String?,
        grade: Int?,
    ): Flow<Resource<List<SchoolClass>>> = flow {
        classesCalls += ClassesCall(search, academicYear, grade)
        emit(Resource.Loading())
        emit(classesAnswer())
    }

    override fun getAcademicYears(): Flow<Resource<List<String>>> = flow {
        academicYearsCalls++
        emit(Resource.Loading())
        emit(academicYearsAnswer())
    }

    override fun getClassDetail(classId: String): Flow<Resource<ClassDetail>> = flow {
        detailCalls += classId
        emit(Resource.Loading())
        emit(detailAnswer())
    }

    override fun getAvailableStudents(classId: String, search: String?): Flow<Resource<List<AvailableStudent>>> =
        flow {
            availableStudentsCalls += AvailableStudentsCall(classId, search)
            emit(Resource.Loading())
            emit(availableStudentsAnswer(search))
        }

    override fun assignStudents(classId: String, studentIds: List<String>): Flow<Resource<Unit>> = flow {
        assignCalls += AssignCall(classId, studentIds)
        emit(Resource.Loading())
        emit(assignAnswer())
    }

    override fun moveStudents(
        classId: String,
        targetClassId: String,
        studentIds: List<String>,
    ): Flow<Resource<Int>> = flow {
        moveCalls += MoveCall(classId, targetClassId, studentIds)
        emit(Resource.Loading())
        emit(moveAnswer())
    }

    override fun unassignStudents(
        classId: String,
        studentIds: List<String>,
        studentStatus: UnassignStudentStatus?,
    ): Flow<Resource<Unit>> = flow {
        unassignCalls += UnassignCall(classId, studentIds, studentStatus)
        emit(Resource.Loading())
        emit(unassignAnswer())
    }
}
