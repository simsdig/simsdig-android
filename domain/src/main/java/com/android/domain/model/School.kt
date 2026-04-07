package com.android.domain.model

import androidx.annotation.DrawableRes

data class School(
    val id: String,
    val name: String,
    val domain: String,
    @DrawableRes val logoResId: Int
)
