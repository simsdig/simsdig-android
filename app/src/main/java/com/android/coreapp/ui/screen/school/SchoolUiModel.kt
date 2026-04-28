package com.android.coreapp.ui.screen.school

import androidx.annotation.DrawableRes

data class SchoolUiModel(
    val id: String,
    val name: String,
    val domain: String,
    @DrawableRes val logoResId: Int
)
