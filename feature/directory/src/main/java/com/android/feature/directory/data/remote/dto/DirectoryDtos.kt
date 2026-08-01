package com.android.feature.directory.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Nested account fields the three list selects embed. `email` is absent on the student select. */
data class DirectoryUserDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("email") val email: String? = null,
)

data class DirectoryClassDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

/** Row shape of `GET /api/students`. */
data class DirectoryStudentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("user") val user: DirectoryUserDto? = null,
    @SerializedName("class") val schoolClass: DirectoryClassDto? = null,
    @SerializedName("gender") val gender: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
    @SerializedName("nipd") val nipd: String? = null,
    @SerializedName("birthPlace") val birthPlace: String? = null,
    @SerializedName("nik") val nik: String? = null,
    @SerializedName("familyCardNumber") val familyCardNumber: String? = null,
)

/**
 * Row shape of `GET /api/teachers` and `GET /api/staff` — identical selects, so one DTO serves both.
 *
 * `address` and `mother` come back as JSON objects; the list screen shows neither, so they are left
 * off rather than modelled here (the detail endpoint in AND-74 is where they matter).
 */
data class DirectoryPersonnelDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("user") val user: DirectoryUserDto? = null,
    @SerializedName("gender") val gender: String? = null,
    @SerializedName("birthPlace") val birthPlace: String? = null,
    @SerializedName("birthDate") val birthDate: String? = null,
    @SerializedName("employmentStatus") val employmentStatus: String? = null,
    @SerializedName("nip") val nip: String? = null,
)
