package com.android.core.common.user.model

data class CurrentUser(
    val user: UserInfo,
    val profile: UserProfile,
    val type: UserType
)

data class UserInfo(
    val id: String,
    val name: String,
    val nickname: String?,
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
        /**
         * The student's rombel, or null while they are unplaced. The only client-side handle on
         * "my class" — Core exposes no `/schedules/me`, so reads that must be scoped to the caller
         * (the timetable) pass this as `classId`.
         */
        val classId: String?,
        val nisn: String?,
        val nipd: String?,
        val nik: String?,
        val birthPlace: String?,
        val birthDate: String?,
        val gender: String?,
        val bloodType: String?,
        val religion: String?,
        val phone: String?,
        val landline: String?,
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
        val headCircumference: Int?,
        val siblings: Int?,
        val numberOfSiblings: Int?,
        val stepSiblings: Int?,
        val adoptedSiblings: Int?,
        val birthOrder: Int?,
        val hobby: String?,
        val dream: String?,
        val nationality: String?,
        val familyStatus: String?,
        val skhun: String?,
        val registrationType: String?,
        val entryDate: String?,
        val hasFormalPaud: Boolean?,
        val hasNonFormalPaud: Boolean?,
        val languageAtHome: String?,
        val elementarySchool: String?,
        val juniorHighSchool: String?,
        val seniorHighSchool: String?,
        val kpsPkh: Boolean?,
        val kip: Boolean?,
        val pip: Boolean?,
        /** Only ever set when [pip] is true; Core's `validatePipConsistency` enforces the pairing. */
        val pipEligibilityReason: String? = null,
        /** The mirror image: only set when [pip] is false. */
        val pipRejectionReason: String? = null,
        val father: ParentInfo?,
        val mother: ParentInfo?,
        val guardian: GuardianInfo?
    ) : UserProfile()

    data class Teacher(
        val id: String,
        val userId: String,
        val nuptk: String?,
        val nik: String?,
        val nip: String?,
        val taxNumber: String?,
        val npwp: String?,
        val gender: String?,
        val birthPlace: String?,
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
        val assignmentDate: String?,
        val taxName: String?,
        val employmentStatus: String?,
        /**
         * Pangkat/golongan as Core's `Rank` key, e.g. "PENATA_MUDA" — never the "III/a" fragment of
         * its label. Null for honorer, who hold neither. Labels live in `ProfileOptions.rank`.
         */
        val rank: String? = null,
        val maritalStatus: String?,
        val spouseName: String?,
        val spouseNip: String?,
        val spouseOccupation: String?,
        val nationality: String?,
        val specialNeeds: List<String>?,
        val father: ParentInfo?,
        val mother: ParentInfo?
    ) : UserProfile()

    data class Staff(
        val id: String,
        val userId: String,
        val nuptk: String?,
        val nik: String?,
        val nip: String?,
        val taxNumber: String?,
        val npwp: String?,
        val gender: String?,
        val birthPlace: String?,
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
        val assignmentDate: String?,
        val taxName: String?,
        val employmentStatus: String?,
        /**
         * Pangkat/golongan as Core's `Rank` key, e.g. "PENATA_MUDA" — never the "III/a" fragment of
         * its label. Null for honorer, who hold neither. Labels live in `ProfileOptions.rank`.
         */
        val rank: String? = null,
        val maritalStatus: String?,
        val spouseName: String?,
        val spouseNip: String?,
        val spouseOccupation: String?,
        val nationality: String?,
        val specialNeeds: List<String>?,
        val father: ParentInfo?,
        val mother: ParentInfo?
    ) : UserProfile()

    data object General : UserProfile()
}


enum class UserType {
    STUDENT,
    TEACHER,
    STAFF,
    GENERAL;

    companion object {
        fun fromString(type: String?): UserType {
            return when (type?.uppercase()) {
                "STUDENT" -> STUDENT
                "TEACHER" -> TEACHER
                "STAFF" -> STAFF
                "GENERAL" -> GENERAL
                else -> GENERAL
            }
        }
    }
}

data class UserAddress(
    val province: LocationItem? = null,
    val regency: LocationItem? = null,
    val district: LocationItem? = null,
    val village: LocationItem? = null,
    val street: String? = null,
    val rt: String? = null,
    val rw: String? = null,
    val country: LocationItem? = null,
    val postalCode: String? = null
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
