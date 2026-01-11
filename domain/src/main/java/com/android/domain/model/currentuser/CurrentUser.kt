package com.android.domain.model.currentuser

data class CurrentUser(
    val user: UserInfo,
    val profile: UserProfile,
    val type: UserType
)

data class UserInfo(
    val id: String,
    val name: String,
    val email: String,
    val image: String?,
    val emailVerified: Boolean,
    val active: Boolean,
    val secondaryEmail: String?,
    val createdAt: String?,
    val updatedAt: String?
)

sealed class UserProfile {
    data class Student(
        val id: String,
        val userId: String,
        val nisn: String?,
        val nipd: String?,
        val nik: String?,
        val birthPlace: String?,
        val birthDate: String?,
        val gender: String?,
        val bloodType: String?,
        val religion: String?,
        val phone: String?,
        val address: UserAddress?,
        val familyCardNumber: String?,
        val birthCertificateNumber: String?,
        val specialNeeds: List<String>?,
        val transportationMode: String?,
        val residenceType: String?,
        val distance: Int?,
        val travelTime: Int?,
        val weight: Int?,
        val height: Int?,
        val siblings: Int?,
        val numberOfSiblings: Int?,
        val birthOrder: Int?,
        val hobby: String?,
        val dream: String?,
        val father: ParentInfo?,
        val mother: ParentInfo?,
        val guardian: GuardianInfo?
    ) : UserProfile()

    data class Teacher(
        val id: String,
        val userId: String,
        val nuptk: String?,
        val nik: String?,
        val npwp: String?,
        val gender: String?,
        val birthDate: String?,
        val bloodType: String?,
        val religion: String?,
        val phone: String?,
        val landline: String?,
        val address: UserAddress?,
        val familyCardNumber: String?,
        val ptkType: String?,
        val ptkPosition: String?,
        val ptkStatus: String?,
        val assignmentDate: String?
    ) : UserProfile()

    data class Staff(
        val id: String,
        val userId: String,
        val nuptk: String?,
        val nik: String?,
        val npwp: String?,
        val gender: String?,
        val birthDate: String?,
        val bloodType: String?,
        val religion: String?,
        val phone: String?,
        val landline: String?,
        val address: UserAddress?,
        val familyCardNumber: String?,
        val ptkType: String?,
        val ptkPosition: String?,
        val ptkStatus: String?,
        val assignmentDate: String?
    ) : UserProfile()

    data object Unknown : UserProfile()
}


enum class UserType {
    STUDENT,
    TEACHER,
    STAFF,
    UNKNOWN;

    companion object {
        fun fromString(type: String?): UserType {
            return when (type?.lowercase()) {
                "student" -> STUDENT
                "teacher" -> TEACHER
                "staff" -> STAFF
                else -> UNKNOWN
            }
        }
    }
}

data class UserAddress(
    val street: String?,
    val rt: String?,
    val rw: String?,
    val subDistrict: String?,
    val district: String?,
    val city: String?,
    val province: String?,
    val country: String?,
    val postalCode: String?,
    val coordinates: Pair<Double, Double>?
)

data class GuardianInfo(
    val name: String?,
    val nik: String?,
    val birthPlace: String?,
    val birthDate: String?,
    val education: String?,
    val occupation: String?,
    val income: String?,
    val phone: String?,
    val specialNeeds: List<String>?
)

/**
 * Informasi orang tua (ayah/ibu) untuk student
 */
data class ParentInfo(
    val name: String?,
    val nik: String?,
    val birthPlace: String?,
    val birthDate: String?,
    val education: String?,
    val occupation: String?,
    val income: String?,
    val phone: String?,
    val specialNeeds: List<String>?
)
