package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

/** [note] is null on an approval, which Gson leaves out of the body. */
data class AchievementVerifyRequest(

	@field:SerializedName("status")
	val status: String,

	@field:SerializedName("note")
	val note: String? = null
)
