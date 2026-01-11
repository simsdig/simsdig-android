package com.android.data.source.remote.dto.response

import com.google.gson.annotations.SerializedName

sealed class Profile {
    data class Student(val data: ProfileStudent) : Profile()
    data class Teacher(val data: ProfileTeacher) : Profile()
    data class Staff(val data: ProfileStaff) : Profile()
    data object Unknown : Profile()

}

data class CurrentUserResponse(

	@field:SerializedName("result")
	val result: Result? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("meta")
	val meta: Meta? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<String?>? = null
)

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

data class Parent(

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

data class Location(

	@field:SerializedName("coordinates")
	val coordinates: List<Int?>? = null,

	@field:SerializedName("type")
	val type: String? = null
)

data class ProfileStudent(

	@field:SerializedName("birthOrder")
	val birthOrder: Int? = null,

	@field:SerializedName("siblings")
	val siblings: Int? = null,

	@field:SerializedName("distance")
	val distance: Int? = null,

	@field:SerializedName("gender")
	val gender: String? = null,

	@field:SerializedName("father")
	val father: Parent? = null,

	@field:SerializedName("transportationMode")
	val transportationMode: String? = null,

	@field:SerializedName("bloodType")
	val bloodType: String? = null,

	@field:SerializedName("specialNeeds")
	val specialNeeds: List<String?>? = null,

	@field:SerializedName("nik")
	val nik: String? = null,

	@field:SerializedName("mother")
	val mother: Parent? = null,

	@field:SerializedName("residenceType")
	val residenceType: String? = null,

	@field:SerializedName("birthPlace")
	val birthPlace: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("nipd")
	val nipd: String? = null,

	@field:SerializedName("guardian")
	val guardian: Guardian? = null,

	@field:SerializedName("height")
	val height: Int? = null,

	@field:SerializedName("travelTime")
	val travelTime: Int? = null,

	@field:SerializedName("headCircumference")
	val headCircumference: Int? = null,

	@field:SerializedName("address")
	val address: Address? = null,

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

	@field:SerializedName("skhun")
	val skhun: String? = null,

	@field:SerializedName("familyCardNumber")
	val familyCardNumber: String? = null,

	@field:SerializedName("religion")
	val religion: String? = null,

	@field:SerializedName("birthCertificateNumber")
	val birthCertificateNumber: String? = null,

	@field:SerializedName("phone")
	val phone: String? = null,

	@field:SerializedName("dream")
	val dream: String? = null,

	@field:SerializedName("landline")
	val landline: String? = null,

	@field:SerializedName("hobby")
	val hobby: String? = null
)

data class User (

	@field:SerializedName("emailVerified")
	val emailVerified: Boolean? = null,

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("createdAt")
	val createdAt: String? = null,

	@field:SerializedName("secondaryEmail")
	val secondaryEmail: String? = null,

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

data class Result(
	val profile: Profile? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("user")
	val user: User? = null
)

data class Meta(
	val any: String? = null
)

data class ProfileTeacher(

    @field:SerializedName("address")
    val address: Address? = null,

    @field:SerializedName("gender")
    val gender: String? = null,

    @field:SerializedName("nuptk")
    val nuptk: String? = null,

    @field:SerializedName("npwp")
    val npwp: String? = null,

    @field:SerializedName("bloodType")
    val bloodType: String? = null,

    @field:SerializedName("ptkPosition")
    val ptkPosition: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("birthDate")
    val birthDate: String? = null,

    @field:SerializedName("familyCardNumber")
    val familyCardNumber: String? = null,

    @field:SerializedName("religion")
    val religion: String? = null,

    @field:SerializedName("nik")
    val nik: String? = null,

    @field:SerializedName("phone")
    val phone: String? = null,

    @field:SerializedName("ptkType")
    val ptkType: String? = null,

    @field:SerializedName("assignmentDate")
    val assignmentDate: String? = null,

    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("landline")
    val landline: String? = null,

    @field:SerializedName("ptkStatus")
    val ptkStatus: String? = null
)

data class ProfileStaff(

    @field:SerializedName("address")
    val address: Address? = null,

    @field:SerializedName("gender")
    val gender: String? = null,

    @field:SerializedName("nuptk")
    val nuptk: String? = null,

    @field:SerializedName("npwp")
    val npwp: String? = null,

    @field:SerializedName("bloodType")
    val bloodType: String? = null,

    @field:SerializedName("ptkPosition")
    val ptkPosition: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("birthDate")
    val birthDate: String? = null,

    @field:SerializedName("familyCardNumber")
    val familyCardNumber: String? = null,

    @field:SerializedName("religion")
    val religion: String? = null,

    @field:SerializedName("nik")
    val nik: String? = null,

    @field:SerializedName("phone")
    val phone: String? = null,

    @field:SerializedName("ptkType")
    val ptkType: String? = null,

    @field:SerializedName("assignmentDate")
    val assignmentDate: String? = null,

    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("landline")
    val landline: String? = null,

    @field:SerializedName("ptkStatus")
    val ptkStatus: String? = null
)