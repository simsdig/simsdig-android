package com.android.core.common.user.mapper

import com.android.core.common.user.remote.dto.request.AddressRequest
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.core.common.user.remote.dto.request.FatherRequest
import com.android.core.common.user.remote.dto.request.GuardianRequest
import com.android.core.common.user.remote.dto.request.LocationItemRequest
import com.android.core.common.user.remote.dto.request.LocationRequest
import com.android.core.common.user.remote.dto.request.MotherRequest
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.ProfileRequest
import com.android.core.common.user.remote.dto.request.UserRequest
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateGuardianInfo
import com.android.core.common.user.model.UpdateUserLocation
import com.android.core.common.user.model.UpdateParentInfo
import com.android.core.common.user.model.UpdateUserAddress
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserType

object UpdateCurrentUserMapper {

    fun toRequest(domain: UpdateCurrentUserRequest): CurrentUserRequest {
        return CurrentUserRequest(
            type = domain.type.toTypePatchable(),
            user = domain.user?.let { user ->
                UserRequest(
                    secondaryEmail = user.secondaryEmail.toPatchable(),
                    image = user.image
                    // nickname sengaja TIDAK dikirim di sini: objek `user` PATCH /users/me hanya
                    // menerima secondaryEmail & image; nickname dikirim di `profile` (lihat Student).
                )
            },
            profile = if (domain.type == UserType.GENERAL) null else domain.profile?.toProfileRequest()
        )
    }

    // GENERAL (role di luar STUDENT/TEACHER/STAFF, mis. admin) WAJIB kirim `type` sebagai literal
    // JSON null -- backend menolak request yg field `type`-nya hilang sama sekali dgn "invalid type"
    // (lihat komentar di `CurrentUserRequest.type`).
    private fun UserType?.toTypePatchable(): Patchable<String> {
        return when (this) {
            UserType.STUDENT -> Patchable.Value("STUDENT")
            UserType.TEACHER -> Patchable.Value("TEACHER")
            UserType.STAFF -> Patchable.Value("STAFF")
            UserType.GENERAL, null -> Patchable.Null
        }
    }

    private fun UpdateUserProfile.toProfileRequest(): ProfileRequest {
        return when (this) {
            is UpdateUserProfile.Student -> toStudentProfileRequest()
            is UpdateUserProfile.Teacher -> toTeacherProfileRequest()
            is UpdateUserProfile.Staff -> toStaffProfileRequest()
            is UpdateUserProfile.General -> ProfileRequest()
        }
    }

    private fun UpdateUserProfile.Student.toStudentProfileRequest(): ProfileRequest {
        return ProfileRequest(
            nickname = nickname.toPatchable(),
            phone = phone.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            gender = gender.toPatchable(),
            religion = religion.toPatchable(),
            bloodType = bloodType.toPatchable(),
            birthCertificateNumber = birthCertificateNumber.toPatchable(),
            familyCardNumber = familyCardNumber.toPatchable(),
            specialNeeds = specialNeeds.toPatchable(),
            height = height.toPatchable(),
            weight = weight.toPatchable(),
            headCircumference = headCircumference.toPatchable(),
            residenceType = residenceType.toPatchable(),
            transportationMode = transportationMode.toPatchable(),
            distance = distance.toPatchable(),
            travelTime = travelTime.toPatchable(),
            hobby = hobby.toPatchable(),
            dream = dream.toPatchable(),
            landline = landline.toPatchable(),
            languageAtHome = languageAtHome.toPatchable(),
            siblings = siblings.toPatchable(),
            numberOfSiblings = numberOfSiblings.toPatchable(),
            stepSiblings = stepSiblings.toPatchable(),
            adoptedSiblings = adoptedSiblings.toPatchable(),
            birthOrder = birthOrder.toPatchable(),
            nationality = nationality.toPatchable(),
            skhun = skhun.toPatchable(),
            registrationType = registrationType.toPatchable(),
            entryDate = entryDate.toPatchable(),
            hasFormalPaud = hasFormalPaud.toPatchable(),
            hasNonFormalPaud = hasNonFormalPaud.toPatchable(),
            elementarySchool = elementarySchool.toPatchable(),
            juniorHighSchool = juniorHighSchool.toPatchable(),
            seniorHighSchool = seniorHighSchool.toPatchable(),
            kpsPkh = kpsPkh.toPatchable(),
            kip = kip.toPatchable(),
            pip = pip.toPatchable(),
            familyStatus = familyStatus.toPatchable(),
            father = father?.let { Patchable.Value(it.toFatherRequest()) } ?: Patchable.Unset,
            mother = mother?.let { Patchable.Value(it.toMotherRequest()) } ?: Patchable.Unset,
            guardian = guardian?.let { Patchable.Value(it.toGuardianRequest()) } ?: Patchable.Unset,
            address = address?.let { Patchable.Value(it.toAddressRequest()) } ?: Patchable.Unset
        )
    }

    private fun UpdateUserProfile.Teacher.toTeacherProfileRequest(): ProfileRequest {
        return ProfileRequest(
            phone = phone.toPatchable(),
            landline = landline.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            gender = gender.toPatchable(),
            religion = religion.toPatchable(),
            bloodType = bloodType.toPatchable(),
            nip = nip.toPatchable(),
            nuptk = nuptk.toPatchable(),
            taxNumber = taxNumber.toPatchable(),
            taxName = taxName.toPatchable(),
            employmentStatus = employmentStatus.toPatchable(),
            maritalStatus = maritalStatus.toPatchable(),
            spouseName = spouseName.toPatchable(),
            spouseNip = spouseNip.toPatchable(),
            spouseOccupation = spouseOccupation.toPatchable(),
            nationality = nationality.toPatchable(),
            specialNeeds = specialNeeds.toPatchable(),
            address = address?.let { Patchable.Value(it.toAddressRequest()) } ?: Patchable.Unset
        )
    }

    private fun UpdateUserProfile.Staff.toStaffProfileRequest(): ProfileRequest {
        return ProfileRequest(
            phone = phone.toPatchable(),
            landline = landline.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            gender = gender.toPatchable(),
            religion = religion.toPatchable(),
            bloodType = bloodType.toPatchable(),
            nip = nip.toPatchable(),
            nuptk = nuptk.toPatchable(),
            taxNumber = taxNumber.toPatchable(),
            taxName = taxName.toPatchable(),
            employmentStatus = employmentStatus.toPatchable(),
            maritalStatus = maritalStatus.toPatchable(),
            spouseName = spouseName.toPatchable(),
            spouseNip = spouseNip.toPatchable(),
            spouseOccupation = spouseOccupation.toPatchable(),
            nationality = nationality.toPatchable(),
            specialNeeds = specialNeeds.toPatchable(),
            address = address?.let { Patchable.Value(it.toAddressRequest()) } ?: Patchable.Unset
        )
    }

    private fun UpdateUserAddress.toAddressRequest(): AddressRequest {
        return AddressRequest(
            street = street.toPatchable(),
            rt = rt.toPatchable(),
            rw = rw.toPatchable(),
            village = village?.let { Patchable.Value(it.toLocationItemRequest()) } ?: Patchable.Null,
            district = district?.let { Patchable.Value(it.toLocationItemRequest()) } ?: Patchable.Null,
            city = city?.let { Patchable.Value(it.toLocationItemRequest()) } ?: Patchable.Null,
            province = province?.let { Patchable.Value(it.toLocationItemRequest()) } ?: Patchable.Null,
            country = country?.let { Patchable.Value(it.toLocationItemRequest()) } ?: Patchable.Null,
            postalCode = postalCode.toPatchable(),
            location = location?.let { Patchable.Value(it.toLocationRequest()) } ?: Patchable.Unset
        )
    }

    private fun LocationItem.toLocationItemRequest(): LocationItemRequest =
        LocationItemRequest(code = code, name = name)

    private fun UpdateUserLocation.toLocationRequest(): LocationRequest {
        return LocationRequest(
            latitude = latitude,
            longitude = longitude
        )
    }

    private fun UpdateParentInfo.toFatherRequest(): FatherRequest {
        return FatherRequest(
            name = name.toPatchable(),
            nik = nik.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            education = education.toPatchable(),
            occupation = occupation.toPatchable(),
            income = income.toPatchable(),
            phone = phone.toPatchable(),
            specialNeeds = specialNeeds.toPatchable()
        )
    }

    private fun UpdateParentInfo.toMotherRequest(): MotherRequest {
        return MotherRequest(
            name = name.toPatchable(),
            nik = nik.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            education = education.toPatchable(),
            occupation = occupation.toPatchable(),
            income = income.toPatchable(),
            phone = phone.toPatchable(),
            specialNeeds = specialNeeds.toPatchable()
        )
    }

    private fun UpdateGuardianInfo.toGuardianRequest(): GuardianRequest {
        return GuardianRequest(
            name = name.toPatchable(),
            nik = nik.toPatchable(),
            birthPlace = birthPlace.toPatchable(),
            birthDate = birthDate.toPatchable(),
            education = education.toPatchable(),
            occupation = occupation.toPatchable(),
            income = income.toPatchable(),
            phone = phone.toPatchable(),
            specialNeeds = specialNeeds.toPatchable()
        )
    }

    private fun <T : Any> T?.toPatchable(): Patchable<T> =
        if (this == null) Patchable.Null else Patchable.Value(this)
}
