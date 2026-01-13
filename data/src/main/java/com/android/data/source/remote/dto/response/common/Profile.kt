package com.android.data.source.remote.dto.response.common

import com.google.gson.annotations.SerializedName

sealed class Profile {
    data class Student(val data: ProfileStudent) : Profile()
    data class Teacher(val data: ProfileTeacher) : Profile()
    data class Staff(val data: ProfileStaff) : Profile()
    data object Unknown : Profile()
}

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

