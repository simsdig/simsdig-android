package com.android.data.source.remote.dto.request

import com.google.gson.annotations.SerializedName

data class CurrentUserRequest(

	@field:SerializedName("profile")
	val profile: ProfileRequest? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("user")
	val user: UserRequest? = null
)

data class ProfileRequest(

	@field:SerializedName("birthOrder")
	val birthOrder: Int? = null,

	@field:SerializedName("siblings")
	val siblings: Int? = null,

	@field:SerializedName("distance")
	val distance: Int? = null,

	@field:SerializedName("gender")
	val gender: String? = null,

	@field:SerializedName("father")
	val father: FatherRequest? = null,

	@field:SerializedName("transportationMode")
	val transportationMode: String? = null,

	@field:SerializedName("bloodType")
	val bloodType: String? = null,

	@field:SerializedName("specialNeeds")
	val specialNeeds: List<String?>? = null,

	@field:SerializedName("nik")
	val nik: String? = null,

	@field:SerializedName("mother")
	val mother: MotherRequest? = null,

	@field:SerializedName("birthPlace")
	val birthPlace: String? = null,

	@field:SerializedName("residenceType")
	val residenceType: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("guardian")
	val guardian: GuardianRequest? = null,

	@field:SerializedName("nipd")
	val nipd: String? = null,

	@field:SerializedName("height")
	val height: Int? = null,

	@field:SerializedName("travelTime")
	val travelTime: Int? = null,

	@field:SerializedName("headCircumference")
	val headCircumference: Int? = null,

	@field:SerializedName("address")
	val address: AddressRequest? = null,

	@field:SerializedName("nisn")
	val nisn: String? = null,

	@field:SerializedName("numberOfSiblings")
	val numberOfSiblings: Int? = null,

	@field:SerializedName("weight")
	val weight: Int? = null,

	@field:SerializedName("userId")
	val userId: String? = null,

	@field:SerializedName("birthDate")
	val birthDate: String? = null,

	@field:SerializedName("familyCardNumber")
	val familyCardNumber: String? = null,

	@field:SerializedName("religion")
	val religion: String? = null,

	@field:SerializedName("skhun")
	val skhun: String? = null,

	@field:SerializedName("birthCertificateNumber")
	val birthCertificateNumber: String? = null,

	@field:SerializedName("dream")
	val dream: String? = null,

	@field:SerializedName("phone")
	val phone: String? = null,

	@field:SerializedName("landline")
	val landline: String? = null,

	@field:SerializedName("hobby")
 	val hobby: String? = null,

	@field:SerializedName("nuptk")
	val nuptk: String? = null,

	@field:SerializedName("npwp")
	val npwp: String? = null,

	@field:SerializedName("ptkType")
	val ptkType: String? = null,

	@field:SerializedName("ptkPosition")
	val ptkPosition: String? = null,

	@field:SerializedName("ptkStatus")
	val ptkStatus: String? = null,

	@field:SerializedName("assignmentDate")
	val assignmentDate: String? = null
)

data class FatherRequest(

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

data class AddressRequest(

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
	val location: LocationRequest? = null,

	@field:SerializedName("subDistrict")
	val subDistrict: String? = null
)

data class MotherRequest(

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

data class GuardianRequest(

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

data class LocationRequest(

	@field:SerializedName("coordinates")
	val coordinates: List<Double?>? = null,

	@field:SerializedName("type")
	val type: String? = null
)

data class UserRequest(
    @field:SerializedName("emailVerified")
    val emailVerified: Boolean? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("createdAt")
    val createdAt: String? = null,

    @field:SerializedName("secondaryEmail")
    val secondaryEmail: String? = null,

    @field:SerializedName("permissions")
    val permissions: List<String?>? = null,

    @field:SerializedName("roles")
    val roles: List<String?>? = null,

    @field:SerializedName("name")
    val name: String? = null,

    @field:SerializedName("active")
    val active: Boolean? = null,

    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("email")
    val email: String? = null,

    @field:SerializedName("updatedAt")
    val updatedAt: String? = null
)
