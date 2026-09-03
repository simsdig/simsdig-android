package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Body of `POST /api/achievements`. `photoKey` is required — an approved achievement is published
 * on the school website, so it must carry its documentation photo — while `attachmentKey` is the
 * optional certificate.
 *
 * There is no `photoUrl` / `attachmentUrl` half: CR-745 collapsed each file to one stored column
 * and derives the URL from the key on every read. The server strips a url it is sent rather than
 * refusing it, so the pair only ever travelled as noise.
 */
data class AchievementRequest(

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
	val attachmentKey: String? = null,
)
