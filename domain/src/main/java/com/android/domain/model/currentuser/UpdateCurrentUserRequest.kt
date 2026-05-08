package com.android.domain.model.currentuser

data class UpdateCurrentUserRequest(
    val type: UserType? = null,
    val user: UpdateUserInfo? = null,
    val profile: UpdateUserProfile? = null
)

data class UpdateUserInfo(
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
        val landline: String? = null,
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
        val headCircumference: Int? = null,
        val siblings: Int? = null,
        val numberOfSiblings: Int? = null,
        val stepSiblings: Int? = null,
        val adoptedSiblings: Int? = null,
        val birthOrder: Int? = null,
        val hobby: String? = null,
        val dream: String? = null,
        val nickname: String? = null,
        val nationality: String? = null,
        val familyStatus: String? = null,
        val skhun: String? = null,
        val registrationType: String? = null,
        val entryDate: String? = null,
        val hasFormalPaud: Boolean? = null,
        val hasNonFormalPaud: Boolean? = null,
        val languageAtHome: String? = null,
        val elementarySchool: String? = null,
        val juniorHighSchool: String? = null,
        val seniorHighSchool: String? = null,
        val kpsPkh: Boolean? = null,
        val kip: Boolean? = null,
        val pip: Boolean? = null,
        val father: UpdateParentInfo? = null,
        val mother: UpdateParentInfo? = null,
        val guardian: UpdateGuardianInfo? = null
    ) : UpdateUserProfile()

    data class Teacher(
        val nuptk: String? = null,
        val nik: String? = null,
        val nip: String? = null,
        val taxNumber: String? = null,
        val npwp: String? = null,
        val gender: String? = null,
        val birthPlace: String? = null,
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
        val assignmentDate: String? = null,
        val taxName: String? = null,
        val employmentStatus: String? = null,
        val maritalStatus: String? = null,
        val spouseName: String? = null,
        val spouseNip: String? = null,
        val spouseOccupation: String? = null,
        val nationality: String? = null,
        val specialNeeds: List<String>? = null,
        val father: UpdateParentInfo? = null,
        val mother: UpdateParentInfo? = null
    ) : UpdateUserProfile()

    data class Staff(
        val nuptk: String? = null,
        val nik: String? = null,
        val nip: String? = null,
        val taxNumber: String? = null,
        val npwp: String? = null,
        val gender: String? = null,
        val birthPlace: String? = null,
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
        val assignmentDate: String? = null,
        val taxName: String? = null,
        val employmentStatus: String? = null,
        val maritalStatus: String? = null,
        val spouseName: String? = null,
        val spouseNip: String? = null,
        val spouseOccupation: String? = null,
        val nationality: String? = null,
        val specialNeeds: List<String>? = null,
        val father: UpdateParentInfo? = null,
        val mother: UpdateParentInfo? = null
    ) : UpdateUserProfile()

    data object General : UpdateUserProfile()
}

data class UpdateUserAddress(
    val street: String? = null,
    val rt: String? = null,
    val rw: String? = null,
    val village: LocationItem? = null,
    val district: LocationItem? = null,
    val city: LocationItem? = null,
    val province: LocationItem? = null,
    val country: LocationItem? = null,
    val postalCode: String? = null,
    val location: UpdateUserLocation? = null
)

data class UpdateUserLocation(
    val latitude: Double? = null,
    val longitude: Double? = null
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

