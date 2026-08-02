package com.android.core.common.user.remote.dto.request

import com.google.gson.annotations.SerializedName

data class CurrentUserRequest(

	@field:SerializedName("profile")
	val profile: ProfileRequest? = null,

	// PATCH /users/me's request schema is a `type`-discriminated oneOf across 4 branches
	// (STUDENT/TEACHER/STAFF/Basic) and marks `type` `required` in EVERY branch -- the Basic
	// (non-student/teacher/staff account) branch requires it present as literal JSON `null`, not
	// omitted. Plain `String?` would get silently omitted when null (see
	// `PatchableTypeAdapterFactory`'s "omit non-Patchable null" rule), which matches no oneOf
	// branch and the backend rejects the request. Patchable lets us always send the key.
	@field:SerializedName("type")
	val type: Patchable<String> = Patchable.Unset,

	@field:SerializedName("user")
	val user: UserRequest? = null
)

data class ProfileRequest(

	// Backend menerima nickname di objek `profile`, bukan `user` (PATCH /users/me).
	@field:SerializedName("nickname")
	val nickname: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthOrder")
	val birthOrder: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("siblings")
	val siblings: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("distance")
	val distance: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("gender")
	val gender: Patchable<String> = Patchable.Unset,

	@field:SerializedName("father")
	val father: Patchable<FatherRequest> = Patchable.Unset,

	@field:SerializedName("transportationMode")
	val transportationMode: Patchable<String> = Patchable.Unset,

	@field:SerializedName("bloodType")
	val bloodType: Patchable<String> = Patchable.Unset,

	@field:SerializedName("specialNeeds")
	val specialNeeds: Patchable<List<String>> = Patchable.Unset,

	@field:SerializedName("nik")
	val nik: Patchable<String> = Patchable.Unset,

	@field:SerializedName("mother")
	val mother: Patchable<MotherRequest> = Patchable.Unset,

	@field:SerializedName("birthPlace")
	val birthPlace: Patchable<String> = Patchable.Unset,

	@field:SerializedName("residenceType")
	val residenceType: Patchable<String> = Patchable.Unset,

	@field:SerializedName("guardian")
	val guardian: Patchable<GuardianRequest> = Patchable.Unset,

	@field:SerializedName("nipd")
	val nipd: Patchable<String> = Patchable.Unset,

	@field:SerializedName("height")
	val height: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("travelTime")
	val travelTime: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("headCircumference")
	val headCircumference: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("address")
	val address: Patchable<AddressRequest> = Patchable.Unset,

	@field:SerializedName("nisn")
	val nisn: Patchable<String> = Patchable.Unset,

	@field:SerializedName("numberOfSiblings")
	val numberOfSiblings: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("weight")
	val weight: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("birthDate")
	val birthDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("familyCardNumber")
	val familyCardNumber: Patchable<String> = Patchable.Unset,

	@field:SerializedName("religion")
	val religion: Patchable<String> = Patchable.Unset,

	@field:SerializedName("skhun")
	val skhun: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthCertificateNumber")
	val birthCertificateNumber: Patchable<String> = Patchable.Unset,

	@field:SerializedName("dream")
	val dream: Patchable<String> = Patchable.Unset,

	@field:SerializedName("phone")
	val phone: Patchable<String> = Patchable.Unset,

	@field:SerializedName("landline")
	val landline: Patchable<String> = Patchable.Unset,

	@field:SerializedName("hobby")
	val hobby: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nuptk")
	val nuptk: Patchable<String> = Patchable.Unset,

	@field:SerializedName("npwp")
	val npwp: Patchable<String> = Patchable.Unset,

	@field:SerializedName("ptkType")
	val ptkType: Patchable<String> = Patchable.Unset,

	@field:SerializedName("ptkPosition")
	val ptkPosition: Patchable<String> = Patchable.Unset,

	@field:SerializedName("ptkStatus")
	val ptkStatus: Patchable<String> = Patchable.Unset,

	@field:SerializedName("assignmentDate")
	val assignmentDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nationality")
	val nationality: Patchable<String> = Patchable.Unset,

	@field:SerializedName("familyStatus")
	val familyStatus: Patchable<String> = Patchable.Unset,

	@field:SerializedName("stepSiblings")
	val stepSiblings: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("adoptedSiblings")
	val adoptedSiblings: Patchable<Int> = Patchable.Unset,

	@field:SerializedName("registrationType")
	val registrationType: Patchable<String> = Patchable.Unset,

	@field:SerializedName("entryDate")
	val entryDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("hasFormalPaud")
	val hasFormalPaud: Patchable<Boolean> = Patchable.Unset,

	@field:SerializedName("hasNonFormalPaud")
	val hasNonFormalPaud: Patchable<Boolean> = Patchable.Unset,

	@field:SerializedName("languageAtHome")
	val languageAtHome: Patchable<String> = Patchable.Unset,

	@field:SerializedName("elementarySchool")
	val elementarySchool: Patchable<String> = Patchable.Unset,

	@field:SerializedName("juniorHighSchool")
	val juniorHighSchool: Patchable<String> = Patchable.Unset,

	@field:SerializedName("seniorHighSchool")
	val seniorHighSchool: Patchable<String> = Patchable.Unset,

	@field:SerializedName("taxName")
	val taxName: Patchable<String> = Patchable.Unset,

	@field:SerializedName("employmentStatus")
	val employmentStatus: Patchable<String> = Patchable.Unset,

	// Pangkat/golongan; sent as stored, see the note on ProfileTeacher.rank.
	@field:SerializedName("rank")
	val rank: Patchable<String> = Patchable.Unset,

	@field:SerializedName("maritalStatus")
	val maritalStatus: Patchable<String> = Patchable.Unset,

	@field:SerializedName("spouseName")
	val spouseName: Patchable<String> = Patchable.Unset,

	@field:SerializedName("spouseNip")
	val spouseNip: Patchable<String> = Patchable.Unset,

	@field:SerializedName("spouseOccupation")
	val spouseOccupation: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nip")
	val nip: Patchable<String> = Patchable.Unset,

	@field:SerializedName("taxNumber")
	val taxNumber: Patchable<String> = Patchable.Unset,

	@field:SerializedName("kpsPkh")
	val kpsPkh: Patchable<Boolean> = Patchable.Unset,

	@field:SerializedName("kip")
	val kip: Patchable<Boolean> = Patchable.Unset,

	@field:SerializedName("pip")
	val pip: Patchable<Boolean> = Patchable.Unset,

	// Core's `validatePipConsistency` rejects a reason that contradicts `pip`, so these two travel
	// with it. A caller without `manage:all` has the whole KPS/KIP/PIP group stripped by
	// `stripKpsKipPipFields` before validation ever runs -- see ProfileFieldPolicy.
	@field:SerializedName("pipEligibilityReason")
	val pipEligibilityReason: Patchable<String> = Patchable.Unset,

	@field:SerializedName("pipRejectionReason")
	val pipRejectionReason: Patchable<String> = Patchable.Unset
)

data class FatherRequest(

	@field:SerializedName("income")
	val income: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nik")
	val nik: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthPlace")
	val birthPlace: Patchable<String> = Patchable.Unset,

	@field:SerializedName("education")
	val education: Patchable<String> = Patchable.Unset,

	@field:SerializedName("occupation")
	val occupation: Patchable<String> = Patchable.Unset,

	@field:SerializedName("phone")
	val phone: Patchable<String> = Patchable.Unset,

	@field:SerializedName("name")
	val name: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthDate")
	val birthDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("specialNeeds")
	val specialNeeds: Patchable<List<String>> = Patchable.Unset
)

data class AddressRequest(
    @field:SerializedName("street") val street: Patchable<String> = Patchable.Unset,
    @field:SerializedName("rt") val rt: Patchable<String> = Patchable.Unset,
    @field:SerializedName("rw") val rw: Patchable<String> = Patchable.Unset,
    @field:SerializedName("village") val village: Patchable<LocationItemRequest> = Patchable.Unset,
    @field:SerializedName("district") val district: Patchable<LocationItemRequest> = Patchable.Unset,
    @field:SerializedName("regency") val city: Patchable<LocationItemRequest> = Patchable.Unset,
    @field:SerializedName("province") val province: Patchable<LocationItemRequest> = Patchable.Unset,
    @field:SerializedName("country") val country: Patchable<LocationItemRequest> = Patchable.Unset,
    @field:SerializedName("postalCode") val postalCode: Patchable<String> = Patchable.Unset,
    @field:SerializedName("location") val location: Patchable<LocationRequest> = Patchable.Unset
)

data class LocationItemRequest(
    @field:SerializedName("code") val code: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class LocationRequest(
    @field:SerializedName("latitude") val latitude: Double? = null,
    @field:SerializedName("longitude") val longitude: Double? = null
)

data class MotherRequest(

	@field:SerializedName("income")
	val income: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nik")
	val nik: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthPlace")
	val birthPlace: Patchable<String> = Patchable.Unset,

	@field:SerializedName("education")
	val education: Patchable<String> = Patchable.Unset,

	@field:SerializedName("occupation")
	val occupation: Patchable<String> = Patchable.Unset,

	@field:SerializedName("phone")
	val phone: Patchable<String> = Patchable.Unset,

	@field:SerializedName("name")
	val name: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthDate")
	val birthDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("specialNeeds")
	val specialNeeds: Patchable<List<String>> = Patchable.Unset
)

data class GuardianRequest(

	@field:SerializedName("income")
	val income: Patchable<String> = Patchable.Unset,

	@field:SerializedName("nik")
	val nik: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthPlace")
	val birthPlace: Patchable<String> = Patchable.Unset,

	@field:SerializedName("education")
	val education: Patchable<String> = Patchable.Unset,

	@field:SerializedName("occupation")
	val occupation: Patchable<String> = Patchable.Unset,

	@field:SerializedName("phone")
	val phone: Patchable<String> = Patchable.Unset,

	@field:SerializedName("name")
	val name: Patchable<String> = Patchable.Unset,

	@field:SerializedName("birthDate")
	val birthDate: Patchable<String> = Patchable.Unset,

	@field:SerializedName("specialNeeds")
	val specialNeeds: Patchable<List<String>> = Patchable.Unset
)

data class UserRequest(
    @field:SerializedName("emailVerified")
    val emailVerified: Boolean? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("createdAt")
    val createdAt: String? = null,

    @field:SerializedName("secondaryEmail")
    val secondaryEmail: Patchable<String> = Patchable.Unset,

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
