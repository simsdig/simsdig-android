package com.android.feature.attendance.data.local

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Keeps only rows carrying every key in [requiredKeys]. Rows saved under R8-renamed names survive an update;
 * Gson maps them with nulls in non-null fields and crashes the reader (SG-298), so the check runs on the JSON.
 */
internal fun <T> Gson.fromSavedList(raw: String, rowClass: Class<T>, vararg requiredKeys: String): List<T> {
    val rows = runCatching { JsonParser.parseString(raw).asJsonArray }.getOrNull() ?: return emptyList()
    return rows.mapNotNull { row ->
        (row as? JsonObject)
            ?.takeIf { obj -> requiredKeys.all { obj.has(it) && !obj.get(it).isJsonNull } }
            ?.let { obj -> runCatching { fromJson(obj, rowClass) }.getOrNull() }
    }
}
