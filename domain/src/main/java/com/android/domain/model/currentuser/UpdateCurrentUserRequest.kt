package com.android.domain.model.currentuser

data class UpdateCurrentUserRequest(
    val type: UserType? = null,
    val user: UpdateUserInfo? = null,
    val profile: UpdateUserProfile? = null
)

data class UpdateUserInfo(
    val name: String? = null,
    val email: String? = null,
    val secondaryEmail: String? = null,
    val image: String? = null
)

sealed class UpdateUserProfile {
    data class Student(
        val nisn: String? = null,
        val nipd: String? = null,
        val nik: String? = null,
        val birthPlace: String? = null,
        val birthDate: String? = null,
        val gender: String? = null,
        val bloodType: String? = null,
        val religion: String? = null,
        val phone: String? = null,
        val address: UpdateUserAddress? = null,
        val familyCardNumber: String? = null,
        val birthCertificateNumber: String? = null,
        val specialNeeds: List<String>? = null,
        val transportationMode: String? = null,
        val residenceType: String? = null,
        val distance: Int? = null,
        val travelTime: Int? = null,
        val weight: Int? = null,
        val height: Int? = null,
        val siblings: Int? = null,
        val numberOfSiblings: Int? = null,
        val birthOrder: Int? = null,
        val hobby: String? = null,
        val dream: String? = null,
        val father: UpdateParentInfo? = null,
        val mother: UpdateParentInfo? = null,
        val guardian: UpdateGuardianInfo? = null
    ) : UpdateUserProfile()

    data class Teacher(
        val nuptk: String? = null,
        val nik: String? = null,
        val npwp: String? = null,
        val gender: String? = null,
        val birthDate: String? = null,
        val bloodType: String? = null,
        val religion: String? = null,
        val phone: String? = null,
        val landline: String? = null,
        val address: UpdateUserAddress? = null,
        val familyCardNumber: String? = null,
        val ptkType: String? = null,
        val ptkPosition: String? = null,
        val ptkStatus: String? = null,
        val assignmentDate: String? = null
    ) : UpdateUserProfile()

    data class Staff(
        val nuptk: String? = null,
        val nik: String? = null,
        val npwp: String? = null,
        val gender: String? = null,
        val birthDate: String? = null,
        val bloodType: String? = null,
        val religion: String? = null,
        val phone: String? = null,
        val landline: String? = null,
        val address: UpdateUserAddress? = null,
        val familyCardNumber: String? = null,
        val ptkType: String? = null,
        val ptkPosition: String? = null,
        val ptkStatus: String? = null,
        val assignmentDate: String? = null
    ) : UpdateUserProfile()
}

data class UpdateUserAddress(
    val provinceCode: String? = null,
    val regencyCode: String? = null,
    val districtCode: String? = null,
    val villageCode: String? = null
)

data class UpdateParentInfo(
    val name: String? = null,
    val nik: String? = null,
    val birthPlace: String? = null,
    val birthDate: String? = null,
    val education: String? = null,
    val occupation: String? = null,
    val income: String? = null,
    val phone: String? = null,
    val specialNeeds: List<String>? = null
)

data class UpdateGuardianInfo(
    val name: String? = null,
    val nik: String? = null,
    val birthPlace: String? = null,
    val birthDate: String? = null,
    val education: String? = null,
    val occupation: String? = null,
    val income: String? = null,
    val phone: String? = null,
    val specialNeeds: List<String>? = null
)

