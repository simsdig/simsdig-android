package com.android.feature.letter.ui.list

import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.util.LetterFormat

/** A request without an id can be neither opened nor keyed in the list; the caller leaves it out. */
internal fun Letter.toApprovalRow(): ApprovalRow = ApprovalRow(
    id = id.orEmpty(),
    subject = subject ?: "Tanpa Judul",
    applicant = applicantName ?: "-",
    typeName = typeName ?: letterType?.let { LetterType.fromApiKey(it).label },
    submitted = "Diajukan ${LetterFormat.zonedDay(createdAt)}",
    relativeDate = LetterFormat.relative(createdAt),
)

internal fun List<Letter>.toApprovalRows(): List<ApprovalRow> =
    map { it.toApprovalRow() }.filter { it.id.isNotBlank() }.distinctBy { it.id }
