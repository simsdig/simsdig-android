package com.android.feature.attendance.data.local

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Reads back a list one of this module's stores saved on the phone, keeping only the rows that
 * carry every key in [requiredKeys].
 *
 * Builds from before SG-163 saved these lists under the field names R8 had assigned, and those rows
 * outlive the update. Gson maps such a row without complaint and leaves `null` in every field
 * Kotlin declares non-null, which then crashes whatever reads it: the evidence store on the next
 * punch (SG-298), the worker on the next replay, the refusal dialog when it is dismissed. So the
 * check runs on the JSON itself, before a row becomes a Kotlin object that claims it cannot be null.
 *
 * A dropped row stays on disk until the store next writes that list, and is skipped on every read
 * until then. A blob that does not parse at all reads as empty, as it always has.
 */
internal fun <T> Gson.fromSavedList(raw: String, rowClass: Class<T>, vararg requiredKeys: String): List<T> {
    val rows = runCatching { JsonParser.parseString(raw).asJsonArray }.getOrNull() ?: return emptyList()
    return rows.mapNotNull { row ->
        (row as? JsonObject)
            ?.takeIf { obj -> requiredKeys.all { obj.has(it) && !obj.get(it).isJsonNull } }
            ?.let { obj -> runCatching { fromJson(obj, rowClass) }.getOrNull() }
    }
}
