package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

data class ExamDetail(
    val id: String,
    val title: String,
    val subjectName: String,
    val ownerName: String,
    val displayStatus: ExamDisplayStatus,
    val description: String?,
    val isScheduled: Boolean,
    val openAt: LocalDateTime?,
    val dueAt: LocalDateTime?,
    val durationMinutes: Int?,
    val questionCount: Int,
    val questionLimit: Int?,
    val passingScore: Int?,
    val showResults: Boolean,
    val showPoints: Boolean,
    val requiresPasscode: Boolean,
    val requireLocation: Boolean,
    val enforceIntegrity: Boolean,
    val appSwitchLimit: Int,
)
