package com.android.data.source.remote.dto.deserializer

import com.android.data.source.remote.dto.response.Profile
import com.android.data.source.remote.dto.response.ProfileStaff
import com.android.data.source.remote.dto.response.ProfileStudent
import com.android.data.source.remote.dto.response.ProfileTeacher
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.lang.reflect.Type

/**
 * Custom deserializer untuk menghandle polymorphic profile response.
 * Deserializer ini akan mendeteksi tipe profile berdasarkan field `type`
 * yang ada di parent object (Result).
 */
class ProfileDeserializer : JsonDeserializer<Profile> {

    companion object {
        const val TYPE_STUDENT = "student"
        const val TYPE_TEACHER = "teacher"
        const val TYPE_STAFF = "staff"
    }

    override fun deserialize(
        json: JsonElement?,
        typeOfT: Type?,
        context: JsonDeserializationContext?
    ): Profile {
        if (json == null || !json.isJsonObject || context == null) {
            return Profile.Unknown
        }

        val jsonObject = json.asJsonObject

        // Deteksi berdasarkan field unik di setiap profile
        return detectProfileType(jsonObject, context)
    }

    private fun detectProfileType(
        jsonObject: JsonObject,
        context: JsonDeserializationContext
    ): Profile {
        return when {
            // Student: memiliki nisn atau nipd
            jsonObject.has("nisn") || jsonObject.has("nipd") -> {
                val profileStudent = context.deserialize<ProfileStudent>(
                    jsonObject,
                    ProfileStudent::class.java
                )
                Profile.Student(profileStudent)
            }

            // Teacher: memiliki nuptk dan ptkPosition (fokus pada posisi mengajar)
            jsonObject.has("nuptk") && jsonObject.has("ptkPosition") &&
            isTeacherType(jsonObject) -> {
                val profileTeacher = context.deserialize<ProfileTeacher>(
                    jsonObject,
                    ProfileTeacher::class.java
                )
                Profile.Teacher(profileTeacher)
            }

            // Staff: memiliki nuptk tapi bukan guru (staff administrasi, dll)
            jsonObject.has("nuptk") -> {
                val profileStaff = context.deserialize<ProfileStaff>(
                    jsonObject,
                    ProfileStaff::class.java
                )
                Profile.Staff(profileStaff)
            }

            else -> Profile.Unknown
        }
    }

    /**
     * Helper function untuk membedakan teacher dengan staff
     * berdasarkan ptkType atau field lainnya
     */
    private fun isTeacherType(jsonObject: JsonObject): Boolean {
        val ptkType = jsonObject.get("ptkType")?.asString?.lowercase()
        return ptkType?.contains("guru") == true ||
               ptkType?.contains("teacher") == true ||
               ptkType?.contains("pengajar") == true
    }
}

