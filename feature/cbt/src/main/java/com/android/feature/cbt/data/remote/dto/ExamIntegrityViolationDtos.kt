package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Body of `POST /exam-attempts/{attemptId}/integrity-violation` (AND-66).
 *
 * **No timestamp field** — the server stamps the event itself, for the same reason attempt start
 * doesn't accept a client IP: a client-supplied time on an evidence row proves nothing. Sending one
 * fails validation.
 */
data class ExamIntegrityViolationRequestDto(
    /** Same enum as the start request's `integritySignals`. */
    @SerializedName("reason") val reason: String,
    /** Optional, max 200 chars — the package name of the service that appeared, and so on. */
    @SerializedName("detail") val detail: String? = null,
)

/** `result` payload of the same endpoint. [recorded] is false when the exam's `enforceIntegrity`
 *  is off, meaning nothing was stored. */
data class ExamIntegrityViolationResultDto(
    @SerializedName("recorded") val recorded: Boolean? = null,
    @SerializedName("violationCount") val violationCount: Int? = null,
)
