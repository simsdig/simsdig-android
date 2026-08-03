package com.android.core.common.user.remote.dto.response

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

	/** The rombel the student is currently assigned to; null until an admin places them in one. */
	@field:SerializedName("classId")
	val classId: String? = null,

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
	val hobby: String? = null,

	@field:SerializedName("nationality")
	val nationality: String? = null,

	@field:SerializedName("familyStatus")
	val familyStatus: String? = null,

	@field:SerializedName("stepSiblings")
	val stepSiblings: Int? = null,

	@field:SerializedName("adoptedSiblings")
	val adoptedSiblings: Int? = null,

	@field:SerializedName("registrationType")
	val registrationType: String? = null,

	@field:SerializedName("entryDate")
	val entryDate: String? = null,

	@field:SerializedName("hasFormalPaud")
	val hasFormalPaud: Boolean? = null,

	@field:SerializedName("hasNonFormalPaud")
	val hasNonFormalPaud: Boolean? = null,

	@field:SerializedName("languageAtHome")
	val languageAtHome: String? = null,

	@field:SerializedName("elementarySchool")
	val elementarySchool: String? = null,

	@field:SerializedName("juniorHighSchool")
	val juniorHighSchool: String? = null,

	@field:SerializedName("seniorHighSchool")
	val seniorHighSchool: String? = null,

	@field:SerializedName("kpsPkh")
	val kpsPkh: Boolean? = null,

	@field:SerializedName("kip")
	val kip: Boolean? = null,

	@field:SerializedName("pip")
	val pip: Boolean? = null,

	@field:SerializedName("pipEligibilityReason")
	val pipEligibilityReason: String? = null,

	@field:SerializedName("pipRejectionReason")
	val pipRejectionReason: String? = null
)

data class ProfileTeacher(

    @field:SerializedName("address")
    val address: Address? = null,

    @field:SerializedName("gender")
    val gender: String? = null,

    @field:SerializedName("nuptk")
    val nuptk: String? = null,

    @field:SerializedName("nip")
    val nip: String? = null,

    @field:SerializedName("taxNumber")
    val taxNumber: String? = null,

    @field:SerializedName("npwp")
    val npwp: String? = null,

    @field:SerializedName("bloodType")
    val bloodType: String? = null,

    @field:SerializedName("ptkPosition")
    val ptkPosition: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("birthPlace")
    val birthPlace: String? = null,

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
    val ptkStatus: String? = null,

    @field:SerializedName("taxName")
    val taxName: String? = null,

    @field:SerializedName("employmentStatus")
    val employmentStatus: String? = null,

    // Pangkat/golongan. Free-form here on purpose: Core enumerates it server-side, but neither this
    // app nor iOS has ever carried the option table, so the value is passed through as stored.
    @field:SerializedName("rank")
    val rank: String? = null,

    @field:SerializedName("maritalStatus")
    val maritalStatus: String? = null,

    @field:SerializedName("spouseName")
    val spouseName: String? = null,

    @field:SerializedName("spouseNip")
    val spouseNip: String? = null,

    @field:SerializedName("spouseOccupation")
    val spouseOccupation: String? = null,

    @field:SerializedName("nationality")
    val nationality: String? = null,

    @field:SerializedName("specialNeeds")
    val specialNeeds: List<String?>? = null,

    @field:SerializedName("father")
    val father: Parent? = null,

    @field:SerializedName("mother")
    val mother: Parent? = null
)

data class ProfileStaff(

    @field:SerializedName("address")
    val address: Address? = null,

    @field:SerializedName("gender")
    val gender: String? = null,

    @field:SerializedName("nuptk")
    val nuptk: String? = null,

    @field:SerializedName("nip")
    val nip: String? = null,

    @field:SerializedName("taxNumber")
    val taxNumber: String? = null,

    @field:SerializedName("npwp")
    val npwp: String? = null,

    @field:SerializedName("bloodType")
    val bloodType: String? = null,

    @field:SerializedName("ptkPosition")
    val ptkPosition: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("birthPlace")
    val birthPlace: String? = null,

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
    val ptkStatus: String? = null,

    @field:SerializedName("taxName")
    val taxName: String? = null,

    @field:SerializedName("employmentStatus")
    val employmentStatus: String? = null,

    // Pangkat/golongan. Free-form here on purpose: Core enumerates it server-side, but neither this
    // app nor iOS has ever carried the option table, so the value is passed through as stored.
    @field:SerializedName("rank")
    val rank: String? = null,

    @field:SerializedName("maritalStatus")
    val maritalStatus: String? = null,

    @field:SerializedName("spouseName")
    val spouseName: String? = null,

    @field:SerializedName("spouseNip")
    val spouseNip: String? = null,

    @field:SerializedName("spouseOccupation")
    val spouseOccupation: String? = null,

    @field:SerializedName("nationality")
    val nationality: String? = null,

    @field:SerializedName("specialNeeds")
    val specialNeeds: List<String?>? = null,

    @field:SerializedName("father")
    val father: Parent? = null,

    @field:SerializedName("mother")
    val mother: Parent? = null
)

