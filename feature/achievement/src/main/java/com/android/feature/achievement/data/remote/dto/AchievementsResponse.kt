package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AchievementsResponse(

	@field:SerializedName("result")
	val result: List<ResultAchievement>? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)

data class ResultAchievement(

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("participantType")
	val participantType: String? = null,

	/**
	 * Who filed the achievement; null once that account is deleted. The edit entry point compares
	 * it against the signed-in user, because Core lets only the reporter or a verifier write
	 * (`E-120005`).
	 */
	@field:SerializedName("submittedById")
	val submittedById: String? = null,

	@field:SerializedName("members")
	val members: List<AchievementMemberDto?>? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("level")
	val level: String? = null,

	@field:SerializedName("date")
	val date: String? = null,

	@field:SerializedName("organizer")
	val organizer: String? = null,

	@field:SerializedName("rank")
	val rank: Int? = null,

	@field:SerializedName("photoUrl")
	val photoUrl: String? = null,

	/**
	 * S3 object key of the documentation photo, null on rows saved before the photo became
	 * mandatory (CR-727). The edit form restates it untouched so the server reads a no-op rather
	 * than a replacement — a key it did not stage itself is refused with `E-120010` (CR-859).
	 */
	@field:SerializedName("photoKey")
	val photoKey: String? = null,

	@field:SerializedName("attachmentUrl")
	val attachmentUrl: String? = null,

	/** S3 object key of the certificate; null exactly when the achievement carries none. */
	@field:SerializedName("attachmentKey")
	val attachmentKey: String? = null,

	@field:SerializedName("status")
	val status: String? = null,

	/** Why a verifier turned the submission down; null unless [status] is `REJECTED`. */
	@field:SerializedName("rejectionNote")
	val rejectionNote: String? = null
)

/**
 * One row of `members`. The participant's name lives under [user] — the row's own [id] is the
 * `AchievementMember` join id, not a user id, and there has never been a `name` beside it.
 */
data class AchievementMemberDto(

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("user")
	val user: AchievementMemberUserDto? = null
)

data class AchievementMemberUserDto(

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("image")
	val image: String? = null
)
