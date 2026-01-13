package com.android.data.mapper

import com.android.data.source.remote.dto.request.AddressRequest
import com.android.data.source.remote.dto.request.CurrentUserRequest
import com.android.data.source.remote.dto.request.FatherRequest
import com.android.data.source.remote.dto.request.GuardianRequest
import com.android.data.source.remote.dto.request.LocationRequest
import com.android.data.source.remote.dto.request.MotherRequest
import com.android.data.source.remote.dto.request.ProfileRequest
import com.android.data.source.remote.dto.request.UserRequest
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UpdateGuardianInfo
import com.android.domain.model.currentuser.UpdateParentInfo
import com.android.domain.model.currentuser.UpdateUserAddress
import com.android.domain.model.currentuser.UpdateUserProfile
import com.android.domain.model.currentuser.UserType

object UpdateCurrentUserMapper {

    fun toRequest(domain: UpdateCurrentUserRequest): CurrentUserRequest {
        return CurrentUserRequest(
            type = domain.type?.toTypeString(),
            user = domain.user?.let { user ->
                UserRequest(
                    name = user.name,
                    email = user.email,
                    secondaryEmail = user.secondaryEmail,
                    image = user.image
                )
            },
            profile = domain.profile?.toProfileRequest()
        )
    }

    private fun UserType.toTypeString(): String {
        return when (this) {
            UserType.STUDENT -> "STUDENT"
            UserType.TEACHER -> "TEACHER"
            UserType.STAFF -> "STAFF"
            UserType.UNKNOWN -> "UNKNOWN"
        }
    }

    private fun UpdateUserProfile.toProfileRequest(): ProfileRequest {
        return when (this) {
            is UpdateUserProfile.Student -> toStudentProfileRequest()
            is UpdateUserProfile.Teacher -> toTeacherProfileRequest()
            is UpdateUserProfile.Staff -> toStaffProfileRequest()
        }
    }

    private fun UpdateUserProfile.Student.toStudentProfileRequest(): ProfileRequest {
        return ProfileRequest(
            nisn = nisn,
            nipd = nipd,
            nik = nik,
            birthPlace = birthPlace,
            birthDate = birthDate,
            gender = gender,
            bloodType = bloodType,
            religion = religion,
            phone = phone,
            address = address?.toAddressRequest(),
            familyCardNumber = familyCardNumber,
            birthCertificateNumber = birthCertificateNumber,
            specialNeeds = specialNeeds,
            transportationMode = transportationMode,
            residenceType = residenceType,
            distance = distance,
            travelTime = travelTime,
            weight = weight,
            height = height,
            siblings = siblings,
            numberOfSiblings = numberOfSiblings,
            birthOrder = birthOrder,
            hobby = hobby,
            dream = dream,
            father = father?.toFatherRequest(),
            mother = mother?.toMotherRequest(),
            guardian = guardian?.toGuardianRequest()
        )
    }

    private fun UpdateUserProfile.Teacher.toTeacherProfileRequest(): ProfileRequest {
        return ProfileRequest(
            nuptk = nuptk,
            nik = nik,
            npwp = npwp,
            gender = gender,
            birthDate = birthDate,
            bloodType = bloodType,
            religion = religion,
            phone = phone,
            landline = landline,
            address = address?.toAddressRequest(),
            familyCardNumber = familyCardNumber,
            ptkType = ptkType,
            ptkPosition = ptkPosition,
            ptkStatus = ptkStatus,
            assignmentDate = assignmentDate
        )
    }

    private fun UpdateUserProfile.Staff.toStaffProfileRequest(): ProfileRequest {
        return ProfileRequest(
            nuptk = nuptk,
            nik = nik,
            npwp = npwp,
            gender = gender,
            birthDate = birthDate,
            bloodType = bloodType,
            religion = religion,
            phone = phone,
            landline = landline,
            address = address?.toAddressRequest(),
            familyCardNumber = familyCardNumber,
            ptkType = ptkType,
            ptkPosition = ptkPosition,
            ptkStatus = ptkStatus,
            assignmentDate = assignmentDate
        )
    }

    private fun UpdateUserAddress.toAddressRequest(): AddressRequest {
        return AddressRequest(
            street = street,
            rt = rt,
            rw = rw,
            subDistrict = subDistrict,
            district = district,
            city = city,
            province = province,
            country = country,
            postalCode = postalCode,
            location = coordinates?.let { (lng, lat) ->
                LocationRequest(
                    type = "Point",
                    coordinates = listOf(lng.toInt(), lat.toInt())
                )
            }
        )
    }

    private fun UpdateParentInfo.toFatherRequest(): FatherRequest {
        return FatherRequest(
            name = name,
            nik = nik,
            birthPlace = birthPlace,
            birthDate = birthDate,
            education = education,
            occupation = occupation,
            income = income,
            phone = phone,
            specialNeeds = specialNeeds
        )
    }

    private fun UpdateParentInfo.toMotherRequest(): MotherRequest {
        return MotherRequest(
            name = name,
            nik = nik,
            birthPlace = birthPlace,
            birthDate = birthDate,
            education = education,
            occupation = occupation,
            income = income,
            phone = phone,
            specialNeeds = specialNeeds
        )
    }

    private fun UpdateGuardianInfo.toGuardianRequest(): GuardianRequest {
        return GuardianRequest(
            name = name,
            nik = nik,
            birthPlace = birthPlace,
            birthDate = birthDate,
            education = education,
            occupation = occupation,
            income = income,
            phone = phone,
            specialNeeds = specialNeeds
        )
    }
}

