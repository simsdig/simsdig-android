package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AchievementResponse(

	@field:SerializedName("result")
	val result: ResultAchievement? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)
