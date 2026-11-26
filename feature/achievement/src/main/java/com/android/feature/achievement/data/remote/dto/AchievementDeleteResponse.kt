package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AchievementDeleteResponse(

	@field:SerializedName("result")
	val result: DeletedAchievement? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null
)

data class DeletedAchievement(

	@field:SerializedName("id")
	val id: String? = null
)
