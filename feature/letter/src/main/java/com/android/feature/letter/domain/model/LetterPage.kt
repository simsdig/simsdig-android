package com.android.feature.letter.domain.model

data class LetterPage<T>(
    val items: List<T>,
    val page: Int,
    val total: Int,
    val hasMore: Boolean,
)
