package com.android.data.source.remote.dto.deserializer

import com.android.data.source.remote.dto.response.common.Profile
import com.android.data.source.remote.dto.response.common.ProfileStaff
import com.android.data.source.remote.dto.response.common.ProfileStudent
import com.android.data.source.remote.dto.response.common.ProfileTeacher
import com.android.data.source.remote.dto.response.Result
import com.android.data.source.remote.dto.response.common.User
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import java.lang.reflect.Type

class ResultDeserializer : JsonDeserializer<Result> {

    companion object {
        const val TYPE_STUDENT = "student"
        const val TYPE_TEACHER = "teacher"
        const val TYPE_STAFF = "staff"
    }

    override fun deserialize(
        json: JsonElement?,
        typeOfT: Type?,
        context: JsonDeserializationContext?
    ): Result? {
        if (json == null || !json.isJsonObject || context == null) {
            return null
        }

        val jsonObject = json.asJsonObject

        val typeElement = jsonObject.get("type")
        val type = if (typeElement == null || typeElement.isJsonNull) null else typeElement.asString

        val user = jsonObject.get("user")?.let { userElement ->
            context.deserialize<User>(userElement, User::class.java)
        }

        val profile = jsonObject.get("profile")?.let { profileElement ->
            if (!profileElement.isJsonObject) return@let null

            when (type?.lowercase()) {
                TYPE_STUDENT -> {
                    val profileStudent = context.deserialize<ProfileStudent>(
                        profileElement,
                        ProfileStudent::class.java
                    )
                    Profile.Student(profileStudent)
                }
                TYPE_TEACHER -> {
                    val profileTeacher = context.deserialize<ProfileTeacher>(
                        profileElement,
                        ProfileTeacher::class.java
                    )
                    Profile.Teacher(profileTeacher)
                }
                TYPE_STAFF -> {
                    val profileStaff = context.deserialize<ProfileStaff>(
                        profileElement,
                        ProfileStaff::class.java
                    )
                    Profile.Staff(profileStaff)
                }
                else -> Profile.Unknown
            }
        }

        return Result(
            profile = profile,
            type = type,
            user = user
        )
    }
}

