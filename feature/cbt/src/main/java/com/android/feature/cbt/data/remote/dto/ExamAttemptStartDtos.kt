package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `exam-attempt-start-request` — payload for `POST /exams/{examId}/attempts`. [latitude]/
 *  [longitude] are mobile-only (AND-53): required by the server when the exam's `requireLocation`
 *  is true (the join is blocked without them), best-effort otherwise. */
data class ExamAttemptStartRequestDto(
    @SerializedName("passcode") val passcode: String? = null,
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("surface") val surface: String = "MOBILE",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    /** Play Integrity Standard token, max 8192 chars (AND-66/CR-539). Optional: omitted on a build
     *  or device that can't mint one, in which case the start is recorded as unverified and let
     *  through rather than refused. Single-use — a retry needs a freshly requested token. */
    @SerializedName("integrityToken") val integrityToken: String? = null,
    /** The client's own findings, each value at most once. An **empty array is meaningful** — it is
     *  stored as a positive "client says clean" claim, and a claim contradicted by Google's verdict
     *  is the signature of a patched APK. Omitting the field instead records "did not check". */
    @SerializedName("integritySignals") val integritySignals: List<String>? = null,
)

/**
 * Subset of `exam-attempt-detail` this feature needs. The response also carries `questions`/
 * `answers`, left undeclared here (Gson ignores unmapped fields) since AND-48 stops at binding the
 * attempt — the exam-taking runner (AND-49) is what actually consumes those.
 */
data class ExamAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
)
