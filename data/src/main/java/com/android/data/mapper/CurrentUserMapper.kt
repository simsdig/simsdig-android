package com.android.data.mapper

import com.android.data.source.remote.dto.response.common.Address
import com.android.data.source.remote.dto.response.GetCurrentUserResponse
import com.android.data.source.remote.dto.response.common.Guardian
import com.android.data.source.remote.dto.response.common.Parent
import com.android.data.source.remote.dto.response.common.Profile
import com.android.data.source.remote.dto.response.common.ProfileStaff
import com.android.data.source.remote.dto.response.common.ProfileStudent
import com.android.data.source.remote.dto.response.common.ProfileTeacher
import com.android.data.source.remote.dto.response.common.User
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.GuardianInfo
import com.android.domain.model.currentuser.ParentInfo
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserInfo
import com.android.domain.model.currentuser.UserProfile
import com.android.domain.model.currentuser.UserType

object CurrentUserMapper {

    fun toDomain(response: GetCurrentUserResponse): CurrentUser? {
        val result = response.result ?: return null
        val user = result.user ?: return null
        val profile = result.profile ?: return null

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
            is Profile.Unknown -> UserProfile.Unknown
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
            siblings = this.siblings,
            numberOfSiblings = this.numberOfSiblings,
            birthOrder = this.birthOrder,
            hobby = this.hobby,
            dream = this.dream,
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
            npwp = this.npwp,
            gender = this.gender,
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
            assignmentDate = this.assignmentDate
        )
    }

    private fun ProfileStaff.toUserProfileStaff(): UserProfile.Staff {
        return UserProfile.Staff(
            id = this.id ?: "",
            userId = this.userId ?: "",
            nuptk = this.nuptk,
            nik = this.nik,
            npwp = this.npwp,
            gender = this.gender,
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
            assignmentDate = this.assignmentDate
        )
    }

    private fun Address.toUserAddress(): UserAddress {
        val coordinates = this.location?.coordinates?.let { coords ->
            if (coords.size >= 2) {
                val lng = coords[0]?.toDouble()
                val lat = coords[1]?.toDouble()
                if (lng != null && lat != null) Pair(lng, lat) else null
            } else null
        }

        return UserAddress(
            street = this.street,
            rt = this.rt,
            rw = this.rw,
            subDistrict = this.subDistrict,
            district = this.district,
            city = this.city,
            province = this.province,
            country = this.country,
            postalCode = this.postalCode,
            coordinates = coordinates
        )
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
