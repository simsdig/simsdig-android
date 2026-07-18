package com.android.feature.lms.data.remote.dto

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import java.lang.reflect.Type

/**
 * The `subject` field arrives from the API either as a plain string OR as a nested object
 * ({ id, name }, matching this backend's master-data convention — see AchievementMemberDto).
 * Plain Gson throws "Expected a string but was BEGIN_OBJECT" on the object form, so this adapter
 * tolerates both shapes and always yields a display string. Wired via @JsonAdapter on
 * [CourseDto.subject]; returns null when nothing usable is present so LmsMappers' fallbacks apply.
 */
class SubjectNameDeserializer : JsonDeserializer<String> {

    private val nameKeys = listOf("name", "subjectName", "title", "label", "code")

    override fun deserialize(
        json: JsonElement?,
        typeOfT: Type?,
        context: JsonDeserializationContext?,
    ): String? {
        if (json == null || json.isJsonNull) return null
        if (json.isJsonPrimitive) return json.asString
        if (json.isJsonObject) {
            val obj = json.asJsonObject
            for (key in nameKeys) {
                val element = obj.get(key)
                if (element != null && element.isJsonPrimitive) return element.asString
            }
        }
        return null
    }
}
