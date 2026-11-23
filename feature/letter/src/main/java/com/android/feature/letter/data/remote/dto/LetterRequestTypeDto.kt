package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `GET /letters/types`. */
data class LetterTypesResponse(

	@field:SerializedName("result")
	val result: List<LetterRequestTypeDto?>? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)

data class LetterFieldDefinitionDto(

	@field:SerializedName("key")
	val key: String? = null,

	@field:SerializedName("label")
	val label: String? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("required")
	val required: Boolean? = null,

	@field:SerializedName("helperText")
	val helperText: String? = null,

	@field:SerializedName("maxLength")
	val maxLength: Int? = null,

	@field:SerializedName("min")
	val min: Long? = null,

	@field:SerializedName("max")
	val max: Long? = null,

	@field:SerializedName("options")
	val options: List<String?>? = null
)

data class LetterUploadRequirementDto(

	@field:SerializedName("key")
	val key: String? = null,

	@field:SerializedName("label")
	val label: String? = null,

	@field:SerializedName("required")
	val required: Boolean? = null,

	@field:SerializedName("description")
	val description: String? = null
)

/** The list names it by `letterTypeDefinition`, the detail by `type`, `/letters/types` as the row itself. */
data class LetterRequestTypeDto(

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("category")
	val category: String? = null,

	@field:SerializedName("description")
	val description: String? = null,

	@field:SerializedName("legacyType")
	val legacyType: String? = null,

	@field:SerializedName("fastLane")
	val fastLane: Boolean? = null,

	@field:SerializedName("fulfillment")
	val fulfillment: String? = null,

	@field:SerializedName("validityRule")
	val validityRule: String? = null,

	@field:SerializedName("fields")
	val fields: List<LetterFieldDefinitionDto?>? = null,

	@field:SerializedName("uploadRequirements")
	val uploadRequirements: List<LetterUploadRequirementDto?>? = null,

	@field:SerializedName("isActive")
	val isActive: Boolean? = null
)

data class LetterHoursDto(

	@field:SerializedName("startTime")
	val startTime: String? = null,

	@field:SerializedName("endTime")
	val endTime: String? = null
)

data class LetterAppointmentDto(

	@field:SerializedName("date")
	val date: String? = null,

	@field:SerializedName("startTime")
	val startTime: String? = null,

	@field:SerializedName("endTime")
	val endTime: String? = null,

	@field:SerializedName("bring")
	val bring: String? = null,

	@field:SerializedName("deadline")
	val deadline: String? = null
)

data class RevisionItemDto(

	@field:SerializedName("item")
	val item: String? = null,

	@field:SerializedName("note")
	val note: String? = null
)
