package com.android.feature.lms.data.remote.dto

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import java.lang.reflect.Type

// `subject` is either a string or `{ id, name }`; plain Gson throws on the object form.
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
