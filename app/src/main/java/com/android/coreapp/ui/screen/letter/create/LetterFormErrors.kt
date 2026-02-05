package com.android.coreapp.ui.screen.letter.create

data class LetterFormErrors(
    val letterType: String? = null,
    val title: String? = null,
    val description: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val attachment: String? = null
)
