package com.android.feature.lms.data.mapper

import com.android.core.common.Constant
import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkItemDto
import com.android.feature.lms.data.remote.dto.SubmissionDto
import com.android.feature.lms.data.remote.dto.TopicDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.model.Topic

/** DTO → domain mappers. All nullability is absorbed here so domain/UI stay null-free. */

fun CourseDto.toDomain(): Course = Course(
    id = id.orEmpty(),
    name = (title ?: name).orEmpty(),
    subject = subject ?: subjectName.orEmpty(),
    className = clazz?.name ?: className ?: rombel.orEmpty(),
    teacherName = owner?.name ?: teacherName ?: ownerName.orEmpty(),
    teacherImage = owner?.image?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) } ?: "",
    materialCount = counts?.materials ?: materialCount ?: 0,
    assignmentCount = counts?.assignments ?: assignmentCount ?: 0,
    grade = grade ?: clazz?.grade ?: 0,
    coverImage = coverImage?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) } ?: "",
    status = status.orEmpty(),
    academicYear = (academicYear ?: clazz?.academicYear).orEmpty(),
    progressCompleted = myProgress?.completed ?: 0,
    progressTotal = myProgress?.total ?: 0,
)

fun CourseDto.toDetail(): com.android.feature.lms.domain.model.CourseDetail =
    com.android.feature.lms.domain.model.CourseDetail(
        id = id.orEmpty(),
        name = (title ?: name).orEmpty(),
        subject = subject ?: subjectName.orEmpty(),
        className = clazz?.name ?: className ?: rombel.orEmpty(),
        teacherName = owner?.name ?: teacherName ?: ownerName.orEmpty(),
        teacherImage = owner?.image?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) } ?: "",
        description = description.orEmpty(),
        studentCount = counts?.students ?: 0,
        quizCount = counts?.quizzes,
        coverImage = coverImage?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) } ?: "",
        status = status.orEmpty(),
        academicYear = (academicYear ?: clazz?.academicYear).orEmpty(),
        progressCompleted = myProgress?.completed ?: 0,
        progressTotal = myProgress?.total ?: 0,
    )

fun MaterialDto.toDomain(): Material = Material(
    id = id.orEmpty(),
    title = title.orEmpty(),
    type = MaterialType.fromString(type),
    topicId = topicId,
    order = order ?: 0,
    isCompleted = isCompleted ?: completed ?: false,
    createdAt = createdAt,
)

/** Full material detail, picked out of the course materials list (no single-material GET exists). */
fun MaterialDto.toDetail(): MaterialDetail = MaterialDetail(
    id = id.orEmpty(),
    title = title.orEmpty(),
    type = MaterialType.fromString(type),
    contentHtml = content ?: body ?: html ?: description.orEmpty(),
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
    isCompleted = isCompleted ?: completed ?: false,
    authorName = authorName.orEmpty(),
    createdAt = createdAt.orEmpty(),
)

fun AttachmentDto.toDomain(): LmsAttachment = LmsAttachment(
    id = id.orEmpty(),
    name = name ?: fileName.orEmpty(),
    url = url ?: fileUrl.orEmpty(),
    type = MaterialType.fromString(type),
)

fun AssignmentDto.toDomain(): Assignment = Assignment(
    id = id.orEmpty(),
    title = title.orEmpty(),
    dueDate = dueAt ?: dueDate ?: deadline,
    points = points ?: maxPoints,
    status = SubmissionStatus.fromString(submissionStatus ?: status),
    topicId = topicId,
    order = order ?: 0,
)

fun TopicDto.toDomain(): Topic = Topic(
    id = id.orEmpty(),
    title = title.orEmpty(),
    order = order ?: 0,
)

fun ReorderClassworkEntry.toDto(): ReorderClassworkItemDto = ReorderClassworkItemDto(
    kind = kind.name,
    id = id,
    order = order,
    topicId = topicId,
)

fun AssignmentDetailDto.toDomain(): AssignmentDetail = AssignmentDetail(
    id = id.orEmpty(),
    title = title.orEmpty(),
    instructionsHtml = instructions ?: description.orEmpty(),
    dueDate = dueAt ?: dueDate ?: deadline,
    points = points ?: maxPoints,
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
    submission = submission?.toDomain(),
)

fun SubmissionDto.toDomain(): Submission = Submission(
    id = id.orEmpty(),
    status = SubmissionStatus.fromString(status),
    grade = grade ?: score,
    submittedAt = submittedAt,
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
)
