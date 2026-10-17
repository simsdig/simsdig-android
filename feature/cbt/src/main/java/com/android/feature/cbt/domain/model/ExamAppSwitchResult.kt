package com.android.feature.cbt.domain.model

import com.android.core.assessment.model.AppSwitchResult

/**
 * Result of `POST /exam-attempts/{attemptId}/app-switch` (AND-51), shared with quizzes through
 * `:core:assessment`. A no-op response — unchanged `appSwitchCount` and `locked` false — is how the
 * server signals the exam has `enforceIntegrity` disabled; the caller compares the count against its
 * last known value to tell the two apart.
 */
typealias ExamAppSwitchResult = AppSwitchResult
