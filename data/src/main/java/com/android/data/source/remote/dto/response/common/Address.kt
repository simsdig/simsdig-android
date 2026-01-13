package com.android.data.source.remote.dto.response.common

import com.google.gson.annotations.SerializedName

data class Address(

	@field:SerializedName("country")
	val country: String? = null,

	@field:SerializedName("rt")
	val rt: String? = null,

	@field:SerializedName("province")
	val province: String? = null,

	@field:SerializedName("rw")
	val rw: String? = null,

	@field:SerializedName("city")
	val city: String? = null,

	@field:SerializedName("street")
	val street: String? = null,

	@field:SerializedName("district")
	val district: String? = null,

	@field:SerializedName("postalCode")
	val postalCode: String? = null,

	@field:SerializedName("location")
	val location: Location? = null,

	@field:SerializedName("subDistrict")
	val subDistrict: String? = null
)

