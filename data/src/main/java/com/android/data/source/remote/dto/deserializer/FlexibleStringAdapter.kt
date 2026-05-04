package com.android.data.source.remote.dto.deserializer

import com.google.gson.TypeAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

/**
 * Handles API fields that may be either a JSON string or a JSON object.
 * For objects, tries to read a "name" field; falls back to null.
 */
class FlexibleStringAdapter : TypeAdapter<String?>() {
    override fun write(out: JsonWriter, value: String?) { out.value(value) }

    override fun read(reader: JsonReader): String? {
        return when (reader.peek()) {
            JsonToken.STRING -> reader.nextString()
            JsonToken.NULL -> { reader.nextNull(); null }
            JsonToken.BEGIN_OBJECT -> {
                reader.beginObject()
                var name: String? = null
                while (reader.hasNext()) {
                    if (reader.nextName() == "name") name = reader.nextString()
                    else reader.skipValue()
                }
                reader.endObject()
                name
            }
            else -> { reader.skipValue(); null }
        }
    }
}
