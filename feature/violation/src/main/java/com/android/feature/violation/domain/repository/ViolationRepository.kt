package com.android.feature.violation.domain.repository

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationType

interface ViolationRepository {

    suspend fun getReports(filter: ViolationReportFilter, page: Int, limit: Int): Resource<ViolationPage<ViolationReport>>

    suspend fun getReport(violationId: String): Resource<ViolationReport>

    suspend fun getActiveTypes(): Resource<List<ViolationType>>

    suspend fun searchStudents(search: String?): Resource<List<StudentOption>>

    suspend fun createReport(report: CreateViolationReport): Resource<ViolationReport>

    suspend fun deleteReport(violationId: String): Resource<Unit>

    suspend fun reviewReport(violationId: String, review: ViolationReview): Resource<Unit>

    suspend fun getStudentPoints(filter: StudentPointsFilter, page: Int, limit: Int): Resource<ViolationPage<StudentPoints>>

    suspend fun getStudentPointsDetail(studentId: String): Resource<StudentPointsDetail>

    /** Null when the account has no student record: an answer, not a failure. */
    suspend fun getOwnPoints(): Resource<OwnViolationPoints?>

    suspend fun getAchievementOptions(studentId: String): Resource<List<AchievementOption>>

    suspend fun recordReduction(studentId: String, reduction: NewPointReduction): Resource<Unit>

    suspend fun getClassOptions(): Resource<List<ClassOption>>
}
