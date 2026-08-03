package com.android.core.common.user.mapper

import com.android.core.common.user.remote.dto.response.Address
import com.android.core.common.user.remote.dto.response.GetCurrentUserResponse
import com.android.core.common.user.remote.dto.response.Guardian
import com.android.core.common.user.remote.dto.response.LocationDto
import com.android.core.common.user.remote.dto.response.Parent
import com.android.core.common.user.remote.dto.response.Profile
import com.android.core.common.user.remote.dto.response.ProfileStaff
import com.android.core.common.user.remote.dto.response.ProfileStudent
import com.android.core.common.user.remote.dto.response.ProfileTeacher
import com.android.core.common.user.remote.dto.response.User
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType

object CurrentUserMapper {

    fun toDomain(response: GetCurrentUserResponse): CurrentUser? {
        val result = response.result ?: return null
        val user = result.user ?: return null
        val profile = result.profile ?: Profile.Unknown

        return CurrentUser(
            user = user.toUserInfo(),
            profile = profile.toUserProfile(),
            type = UserType.fromString(result.type)
        )
    }

    private fun User.toUserInfo(): UserInfo {
        return UserInfo(
            id = this.id ?: "",
            name = this.name ?: "",
            nickname = this.nickname,
            email = this.email ?: "",
            image = this.image,
            emailVerified = this.emailVerified ?: false,
            active = this.active ?: false,
            secondaryEmail = this.secondaryEmail,
            createdAt = this.createdAt,
            updatedAt = this.updatedAt
        )
    }

    /**
     * Maps a parsed [Profile] on its own, for callers that read the same `{ user, type, profile }`
     * shape from an endpoint other than `/api/users/me` — the admin directory reads it from
     * `GET /api/users/{userId}` and from the role-scoped detail endpoints. A null profile (an
     * account with no role profile attached) becomes [UserProfile.General].
     */
    fun toDomainProfile(profile: Profile?): UserProfile = profile?.toUserProfile() ?: UserProfile.General

    private fun Profile.toUserProfile(): UserProfile {
        return when (this) {
            is Profile.Student -> this.data.toUserProfileStudent()
            is Profile.Teacher -> this.data.toUserProfileTeacher()
            is Profile.Staff -> this.data.toUserProfileStaff()
            is Profile.Unknown -> UserProfile.General
        }
    }

    private fun ProfileStudent.toUserProfileStudent(): UserProfile.Student {
        return UserProfile.Student(
            id = this.id ?: "",
            userId = this.userId ?: "",
            classId = this.classId?.takeIf { it.isNotBlank() },
            nisn = this.nisn,
            nipd = this.nipd,
            nik = this.nik,
            birthPlace = this.birthPlace,
            birthDate = this.birthDate,
            gender = this.gender,
            bloodType = this.bloodType,
            religion = this.religion,
            phone = this.phone,
            landline = this.landline,
            address = this.address?.toUserAddress(),
            familyCardNumber = this.familyCardNumber,
            birthCertificateNumber = this.birthCertificateNumber,
            specialNeeds = this.specialNeeds?.filterNotNull(),
            transportationMode = this.transportationMode,
            residenceType = this.residenceType,
            distance = this.distance,
            travelTime = this.travelTime,
            weight = this.weight,
            height = this.height,
            headCircumference = this.headCircumference,
            siblings = this.siblings,
            numberOfSiblings = this.numberOfSiblings,
            stepSiblings = this.stepSiblings,
            adoptedSiblings = this.adoptedSiblings,
            birthOrder = this.birthOrder,
            hobby = this.hobby,
            dream = this.dream,
            nationality = this.nationality,
            familyStatus = this.familyStatus,
            skhun = this.skhun,
            registrationType = this.registrationType,
            entryDate = this.entryDate,
            hasFormalPaud = this.hasFormalPaud,
            hasNonFormalPaud = this.hasNonFormalPaud,
            languageAtHome = this.languageAtHome,
            elementarySchool = this.elementarySchool,
            juniorHighSchool = this.juniorHighSchool,
            seniorHighSchool = this.seniorHighSchool,
            kpsPkh = this.kpsPkh,
            kip = this.kip,
            pip = this.pip,
            pipEligibilityReason = this.pipEligibilityReason,
            pipRejectionReason = this.pipRejectionReason,
            father = this.father?.toParentInfo(),
            mother = this.mother?.toParentInfo(),
            guardian = this.guardian?.toGuardianInfo()
        )
    }

    private fun ProfileTeacher.toUserProfileTeacher(): UserProfile.Teacher {
        return UserProfile.Teacher(
            id = this.id ?: "",
            userId = this.userId ?: "",
            nuptk = this.nuptk,
            nik = this.nik,
            nip = this.nip,
            taxNumber = this.taxNumber,
            npwp = this.npwp,
            gender = this.gender,
            birthPlace = this.birthPlace,
            birthDate = this.birthDate,
            bloodType = this.bloodType,
            religion = this.religion,
            phone = this.phone,
            landline = this.landline,
            address = this.address?.toUserAddress(),
            familyCardNumber = this.familyCardNumber,
            ptkType = this.ptkType,
            ptkPosition = this.ptkPosition,
            ptkStatus = this.ptkStatus,
            assignmentDate = this.assignmentDate,
            taxName = this.taxName,
            employmentStatus = this.employmentStatus,
            rank = this.rank,
            maritalStatus = this.maritalStatus,
            spouseName = this.spouseName,
            spouseNip = this.spouseNip,
            spouseOccupation = this.spouseOccupation,
            nationality = this.nationality,
            specialNeeds = this.specialNeeds?.filterNotNull(),
            father = this.father?.toParentInfo(),
            mother = this.mother?.toParentInfo()
        )
    }

    private fun ProfileStaff.toUserProfileStaff(): UserProfile.Staff {
        return UserProfile.Staff(
            id = this.id ?: "",
            userId = this.userId ?: "",
            nuptk = this.nuptk,
            nik = this.nik,
            nip = this.nip,
            taxNumber = this.taxNumber,
            npwp = this.npwp,
            gender = this.gender,
            birthPlace = this.birthPlace,
            birthDate = this.birthDate,
            bloodType = this.bloodType,
            religion = this.religion,
            phone = this.phone,
            landline = this.landline,
            address = this.address?.toUserAddress(),
            familyCardNumber = this.familyCardNumber,
            ptkType = this.ptkType,
            ptkPosition = this.ptkPosition,
            ptkStatus = this.ptkStatus,
            assignmentDate = this.assignmentDate,
            taxName = this.taxName,
            employmentStatus = this.employmentStatus,
            rank = this.rank,
            maritalStatus = this.maritalStatus,
            spouseName = this.spouseName,
            spouseNip = this.spouseNip,
            spouseOccupation = this.spouseOccupation,
            nationality = this.nationality,
            specialNeeds = this.specialNeeds?.filterNotNull(),
            father = this.father?.toParentInfo(),
            mother = this.mother?.toParentInfo()
        )
    }

    private fun Address.toUserAddress(): UserAddress {
        return UserAddress(
            province = this.province?.toLocationItem(),
            regency = this.regency?.toLocationItem(),
            district = this.district?.toLocationItem(),
            village = this.village?.toLocationItem(),
            street = this.street,
            rt = this.rt,
            rw = this.rw,
            country = this.country?.toLocationItem(),
            postalCode = this.postalCode
        )
    }

    private fun LocationDto.toLocationItem(): LocationItem? {
        val c = code ?: return null
        val n = name ?: return null
        return LocationItem(code = c, name = n)
    }

    private fun Guardian.toGuardianInfo(): GuardianInfo {
        return GuardianInfo(
            name = this.name,
            nik = this.nik,
            birthPlace = this.birthPlace,
            birthDate = this.birthDate,
            education = this.education,
            occupation = this.occupation,
            income = this.income,
            phone = this.phone,
            specialNeeds = this.specialNeeds?.filterNotNull()
        )
    }

    private fun Parent.toParentInfo(): ParentInfo {
        return ParentInfo(
            name = this.name,
            nik = this.nik,
            birthPlace = this.birthPlace,
            birthDate = this.birthDate,
            education = this.education,
            occupation = this.occupation,
            income = this.income,
            phone = this.phone,
            specialNeeds = this.specialNeeds?.filterNotNull()
        )
    }


}
