package com.android.feature.achievement.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
import com.google.gson.annotations.SerializedName

data class AchievementUpdateRequest(

	@field:SerializedName("participantType")
	val participantType: String? = null,

	@field:SerializedName("members")
	val members: List<String>? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("level")
	val level: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("date")
	val date: String? = null,

	@field:SerializedName("organizer")
	val organizer: String? = null,

	@field:SerializedName("rank")
	val rank: Int? = null,

	@field:SerializedName("photoKey")
	val photoKey: String? = null,

	@field:SerializedName("attachmentKey")
	val attachmentKey: Patchable<String> = Patchable.Unset,
) : PatchableBody
