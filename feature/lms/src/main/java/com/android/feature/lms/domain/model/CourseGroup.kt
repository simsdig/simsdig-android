package com.android.feature.lms.domain.model

// One group of a course group set, shared by group assignments (SG-262) and group quizzes (SG-264).
data class CourseGroup(
    val id: String,
    val name: String,
    val members: List<GroupMember>,
)

data class GroupMember(
    val id: String,
    val name: String,
    val imageUrl: String,
)
