package com.android.data.source.remote.dto.response.common

import com.google.gson.annotations.SerializedName

data class Guardian(

	@field:SerializedName("income")
	val income: String? = null,

	@field:SerializedName("nik")
	val nik: String? = null,

	@field:SerializedName("birthPlace")
	val birthPlace: String? = null,

	@field:SerializedName("education")
	val education: String? = null,

	@field:SerializedName("occupation")
	val occupation: String? = null,

	@field:SerializedName("phone")
	val phone: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("birthDate")
	val birthDate: String? = null,

	@field:SerializedName("specialNeeds")
	val specialNeeds: List<String?>? = null
)

