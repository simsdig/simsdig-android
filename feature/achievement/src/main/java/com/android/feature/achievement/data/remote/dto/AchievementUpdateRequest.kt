package com.android.feature.achievement.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
import com.google.gson.annotations.SerializedName

/**
 * Body of `PATCH /api/achievements/{id}`. Every field is optional and an absent key means "leave
 * this column alone", so the form sends only what it actually carries.
 *
 * [attachmentKey] is [Patchable] rather than a plain nullable string because the certificate is the
 * one field where absent and null mean different things: absent leaves it, an explicit `null`
 * clears it, and Gson drops a plain null instead of writing one. Core refuses that null from anyone
 * without `verify:achievement` (`E-120006`, CR-727), which is why the form offers the clear control
 * to a verifier only.
 *
 * [photoKey] stays a plain nullable string on purpose: the documentation photo may be replaced but
 * never cleared, so this app has no reason to serialise a null for it — and a dropped null is
 * exactly the "absent" that keeps a pre-CR-727 row with no stored photo editable.
 *
 * `photoUrl` / `attachmentUrl` are absent entirely: CR-745 dropped them from the write schema and
 * derives both from the key on every read.
 */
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
