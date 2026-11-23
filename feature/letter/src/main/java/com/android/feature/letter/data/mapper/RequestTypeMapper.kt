package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.LetterAppointmentDto
import com.android.feature.letter.data.remote.dto.LetterFieldDefinitionDto
import com.android.feature.letter.data.remote.dto.LetterHoursDto
import com.android.feature.letter.data.remote.dto.LetterRequestTypeDto
import com.android.feature.letter.data.remote.dto.LetterUploadRequirementDto
import com.android.feature.letter.data.remote.dto.LetterTypesResponse
import com.android.feature.letter.data.remote.dto.RevisionItemDto
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestCategory
import com.android.feature.letter.domain.model.request.RequestField
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.domain.model.request.UploadRequirement
import com.android.feature.letter.domain.model.request.ValidityRule
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.time.LocalDate

/** The type master (`GET /letters/types`, a detail's `type`) and the answers a form sends against it. */
object RequestTypeMapper {

    private const val START = "start"
    private const val END = "end"

    // ---- type master ----

    fun toRequestTypes(response: LetterTypesResponse): List<RequestType> =
        response.result.orEmpty().mapNotNull { it?.let(::toRequestType) }

    /** A type without an id or a name cannot be filed or shown, so it is dropped. */
    fun toRequestType(dto: LetterRequestTypeDto): RequestType? {
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        val name = dto.name?.takeIf { it.isNotBlank() } ?: return null
        return RequestType(
            id = id,
            name = name,
            category = RequestCategory.from(dto.category),
            description = dto.description?.takeIf { it.isNotBlank() },
            legacyType = dto.legacyType?.takeIf { it.isNotBlank() }?.let(LetterType::fromApiKey),
            fastLane = dto.fastLane ?: false,
            fulfillment = Fulfillment.from(dto.fulfillment),
            validityRule = ValidityRule.from(dto.validityRule),
            fields = dto.fields.orEmpty().mapNotNull { it?.toField() },
            uploadRequirements = dto.uploadRequirements.orEmpty().mapNotNull { it?.toRequirement() },
            // A detail's `type` and an older server may not send it; absent means the type is in use.
            isActive = dto.isActive ?: true,
        )
    }

    private fun LetterFieldDefinitionDto.toField(): RequestField? {
        val fieldKey = key?.takeIf { it.isNotBlank() } ?: return null
        return RequestField(
            key = fieldKey,
            label = label?.takeIf { it.isNotBlank() } ?: fieldKey,
            kind = FieldKind.from(type),
            required = required ?: false,
            helperText = helperText?.takeIf { it.isNotBlank() },
            maxLength = maxLength,
            min = min,
            max = max,
            options = options.orEmpty().filterNotNull().filter { it.isNotBlank() },
        )
    }

    private fun LetterUploadRequirementDto.toRequirement(): UploadRequirement? {
        val requirementKey = key?.takeIf { it.isNotBlank() } ?: return null
        return UploadRequirement(
            key = requirementKey,
            label = label?.takeIf { it.isNotBlank() } ?: requirementKey,
            required = required ?: true,
            description = description?.takeIf { it.isNotBlank() },
        )
    }

    // ---- small blocks ----

    fun toAppointment(dto: LetterAppointmentDto?): Appointment? {
        val date = dto?.date?.takeIf { it.isNotBlank() } ?: return null
        return Appointment(
            date = date.take(ISO_DAY_LENGTH),
            startTime = dto.startTime.orEmpty(),
            endTime = dto.endTime.orEmpty(),
            bring = dto.bring.orEmpty(),
            deadline = dto.deadline?.takeIf { it.isNotBlank() }?.take(ISO_DAY_LENGTH),
        )
    }

    fun toRevisionItems(items: List<RevisionItemDto?>?): List<RevisionItem> =
        items.orEmpty().mapNotNull { dto ->
            val item = dto?.item?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            RevisionItem(item = item, note = dto.note.orEmpty())
        }

    fun toHours(start: String?, end: String?): Hours? {
        val from = start?.takeIf { it.isNotBlank() } ?: return null
        val to = end?.takeIf { it.isNotBlank() } ?: return null
        return Hours(startTime = from, endTime = to)
    }

    fun toDto(hours: Hours?): LetterHoursDto? =
        hours?.let { LetterHoursDto(startTime = it.startTime, endTime = it.endTime) }

    // ---- answers ----

    /** A blank text answer is left out, so an optional field the applicant skipped is not sent as "". */
    fun toJson(values: Map<String, RequestFieldValue>): JsonObject {
        val json = JsonObject()
        values.forEach { (key, value) ->
            when (value) {
                is RequestFieldValue.Text ->
                    value.value.trim().takeIf { it.isNotEmpty() }?.let { json.addProperty(key, it) }
                is RequestFieldValue.Number -> json.addProperty(key, value.value)
                is RequestFieldValue.Date -> json.addProperty(key, value.value.toString())
                is RequestFieldValue.DateRange -> json.add(
                    key,
                    JsonObject().apply {
                        addProperty(START, value.start.toString())
                        addProperty(END, value.end.toString())
                    },
                )
                is RequestFieldValue.Time -> json.addProperty(key, value.value)
            }
        }
        return json
    }

    /** Reads the stored answers by the type's field definitions; an answer that does not fit its kind is dropped. */
    fun fromJson(fields: List<RequestField>, json: JsonObject?): Map<String, RequestFieldValue> {
        if (json == null) return emptyMap()
        val result = LinkedHashMap<String, RequestFieldValue>()
        fields.forEach { field ->
            val value = decode(field.kind, json.get(field.key)) ?: return@forEach
            result[field.key] = value
        }
        return result
    }

    private fun decode(kind: FieldKind, element: JsonElement?): RequestFieldValue? {
        if (element == null || element is JsonNull) return null
        return when (kind) {
            FieldKind.NUMBER -> element.asPrimitiveOrNull()?.let { primitive ->
                if (primitive.isNumber) primitive.asBigDecimal.toLong()
                else primitive.asString.trim().toLongOrNull()
            }?.let(RequestFieldValue::Number)
            FieldKind.DATE -> element.asPrimitiveOrNull()?.asString?.let(::parseDay)?.let(RequestFieldValue::Date)
            FieldKind.DATE_RANGE -> {
                val range = element.takeIf { it.isJsonObject }?.asJsonObject ?: return null
                val start = range.get(START)?.asPrimitiveOrNull()?.asString?.let(::parseDay)
                val end = range.get(END)?.asPrimitiveOrNull()?.asString?.let(::parseDay)
                if (start != null && end != null) RequestFieldValue.DateRange(start, end) else null
            }
            FieldKind.TIME -> element.asPrimitiveOrNull()?.asString?.trim()
                ?.takeIf { it.isNotEmpty() }?.let(RequestFieldValue::Time)
            FieldKind.TEXT, FieldKind.TEXTAREA, FieldKind.SELECT, FieldKind.EMAIL, FieldKind.PHONE ->
                element.asPrimitiveOrNull()?.asString?.takeIf { it.isNotBlank() }?.let(RequestFieldValue::Text)
        }
    }

    private fun JsonElement.asPrimitiveOrNull(): JsonPrimitive? =
        if (isJsonPrimitive) asJsonPrimitive else null

    // The first ten characters, so an ISO date-time never slides a day with the zone.
    private fun parseDay(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim().take(ISO_DAY_LENGTH)) }.getOrNull()

    private const val ISO_DAY_LENGTH = 10
}
