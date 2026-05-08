package com.android.data.mapper

import com.android.data.source.remote.dto.response.common.Address
import com.android.data.source.remote.dto.response.GetCurrentUserResponse
import com.android.data.source.remote.dto.response.common.Guardian
import com.android.data.source.remote.dto.response.common.LocationDto
import com.android.data.source.remote.dto.response.common.Parent
import com.android.data.source.remote.dto.response.common.Profile
import com.android.data.source.remote.dto.response.common.ProfileStaff
import com.android.data.source.remote.dto.response.common.ProfileStudent
import com.android.data.source.remote.dto.response.common.ProfileTeacher
import com.android.data.source.remote.dto.response.common.User
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.GuardianInfo
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.model.currentuser.ParentInfo
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserInfo
import com.android.domain.model.currentuser.UserProfile
import com.android.domain.model.currentuser.UserType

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
            email = this.email ?: "",
            image = this.image,
            emailVerified = this.emailVerified ?: false,
            active = this.active ?: false,
            secondaryEmail = this.secondaryEmail,
            createdAt = this.createdAt,
            updatedAt = this.updatedAt
        )
    }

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
            nickname = this.nickname,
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
