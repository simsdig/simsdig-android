package com.android.core.common.user.remote.serializer

import android.util.Log
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
import com.google.gson.Gson
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import java.lang.reflect.Modifier

class PatchableTypeAdapterFactory : TypeAdapterFactory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any?> create(gson: Gson, type: TypeToken<T>): TypeAdapter<T>? {
        val rawType = type.rawType
        // The current-user request DTOs, recognised by package because they predate the marker,
        // plus anything anywhere that opts in by implementing PatchableBody.
        val name = rawType.name
        val optedIn = name.startsWith("com.android.core.common.user.remote.dto.request") ||
            PatchableBody::class.java.isAssignableFrom(rawType)
        if (!optedIn) return null
        if (Patchable::class.java.isAssignableFrom(rawType)) return null

        return object : TypeAdapter<T>() {
            override fun write(out: JsonWriter, value: T?) {
                if (value == null) { out.writeExplicitNull(); return }
                out.beginObject()
                var klass: Class<*>? = value.javaClass
                while (klass != null && klass != Any::class.java) {
                    for (field in klass.declaredFields) {
                        if (Modifier.isStatic(field.modifiers)) continue
                        field.isAccessible = true
                        val serializedName = field.getAnnotation(SerializedName::class.java)?.value
                            ?: continue
                        val fieldValue = try {
                            field.get(value)
                        } catch (e: Exception) {
                            Log.e("PatchableSerializer", "Cannot read field $serializedName", e)
                            continue
                        }
                        when (fieldValue) {
                            is Patchable.Unset -> { /* omit key */ }
                            is Patchable.Null -> {
                                out.name(serializedName)
                                out.writeExplicitNull()
                            }
                            is Patchable.Value<*> -> {
                                out.name(serializedName)
                                val inner = fieldValue.value
                                if (inner == null) {
                                    out.writeExplicitNull()
                                } else {
                                    gson.toJson(inner, inner.javaClass, out)
                                }
                            }
                            null -> { /* omit non-Patchable null */ }
                            else -> {
                                out.name(serializedName)
                                gson.toJson(fieldValue, fieldValue.javaClass, out)
                            }
                        }
                    }
                    klass = klass.superclass
                }
                out.endObject()
            }

            override fun read(`in`: JsonReader): T? {
                `in`.skipValue()
                return null
            }
        } as TypeAdapter<T>
    }
}

/**
 * [JsonWriter.nullValue] silently drops the preceding [JsonWriter.name] too when the writer's
 * `serializeNulls` is off (the app's shared production Gson has it off by default so unrelated
 * request bodies don't grow stray `"field":null` noise) -- so a plain `out.nullValue()` here would
 * never actually reach the wire, defeating the whole point of the explicit [Patchable.Null] /
 * `Value(null)` sentinels. Flip the writer's own flag just for this one write.
 */
private fun JsonWriter.writeExplicitNull() {
    val original = serializeNulls
    serializeNulls = true
    try {
        nullValue()
    } finally {
        serializeNulls = original
    }
}
