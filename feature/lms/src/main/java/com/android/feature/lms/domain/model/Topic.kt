package com.android.feature.lms.domain.model

/** A course topic ("Bab") grouping classwork. Section order in the merged Pembelajaran list. */
data class Topic(
    val id: String,
    val title: String,
    val order: Int,
)
