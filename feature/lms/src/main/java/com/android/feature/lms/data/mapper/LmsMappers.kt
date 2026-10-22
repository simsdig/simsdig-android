package com.android.feature.lms.data.mapper

import com.android.core.common.Constant
import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkItemDto
import com.android.feature.lms.data.remote.dto.SubmissionSummaryDto
import com.android.feature.lms.data.remote.dto.TopicDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.AttachmentKind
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
    fileUrl = fileUrl.orEmpty(),
    fileName = fileName.orEmpty(),
    linkUrl = linkUrl.orEmpty(),
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
    isCompleted = isCompleted ?: completed ?: false,
    authorName = authorName.orEmpty(),
    createdAt = createdAt.orEmpty(),
)

fun AttachmentDto.toDomain(): LmsAttachment {
    // `kind` (FILE|LINK) is what every attachment schema sends; `type` is only read as a fallback
    // for older/best-effort shapes. It decides which URL field actually holds the target.
    val attachmentKind = AttachmentKind.fromString(kind ?: type)
    return LmsAttachment(
        id = id.orEmpty(),
        name = (name ?: fileName).orEmpty(),
        url = when (attachmentKind) {
            AttachmentKind.LINK -> linkUrl ?: url.orEmpty()
            AttachmentKind.FILE -> fileUrl ?: url.orEmpty()
        },
        kind = attachmentKind,
        mimeType = mimeType.orEmpty(),
    )
}

fun AssignmentDto.toDomain(): Assignment = Assignment(
    id = id.orEmpty(),
    title = title.orEmpty(),
    dueDate = dueAt ?: dueDate ?: deadline,
    points = points ?: maxPoints,
    // `status` on the assignment is its own lifecycle (PUBLISHED|CLOSED) — reading it as a
    // submission status made every tugas look "Belum dikumpulkan". The turn-in state is mySubmission.
    status = SubmissionStatus.fromString(mySubmission?.status ?: submissionStatus),
    topicId = topicId,
    order = order ?: 0,
    submittedAt = mySubmission?.submittedAt,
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
    allowLate = allowLate ?: false,
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
    submission = (mySubmission ?: submission)?.toDomain(),
)

/** Summary shape off `assignment.mySubmission` — no text/feedback/attachments exist on it. */
fun SubmissionSummaryDto.toDomain(): Submission = Submission(
    id = id.orEmpty(),
    status = SubmissionStatus.fromString(status),
    grade = score,
    submittedAt = submittedAt,
)

/** Full shape off `POST`/`GET /assignments/{id}/submissions`, carrying feedback and attachments. */
fun AssignmentSubmissionDto.toDomain(): Submission = Submission(
    id = id.orEmpty(),
    status = SubmissionStatus.fromString(status),
    grade = score,
    submittedAt = submittedAt,
    textContent = textContent?.takeIf { it.isNotBlank() },
    feedback = feedback?.takeIf { it.isNotBlank() },
    attachments = attachments?.map { it.toDomain() }.orEmpty(),
)
