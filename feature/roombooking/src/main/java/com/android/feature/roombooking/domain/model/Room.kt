package com.android.feature.roombooking.domain.model

/**
 * A bookable room, projected for the picker/list. Building and location names come from the room's
 * nested `building` object (the `/facility/locations` and `/facility/buildings` list endpoints are
 * admin-only, so a booker never calls them).
 */
data class Room(
    val id: String,
    val name: String,
    val type: RoomType,
    val code: String?,
    val floor: Int?,
    val capacity: Int?,
    val imageUrl: String?,
    val buildingName: String?,
    val locationName: String?,
)

/** Kind of room, mirroring the backend `type` enum; [OTHER] is a defensive fallback. */
enum class RoomType {
    CLASSROOM,
    PRINCIPAL_TEACHER_ROOM,
    LABORATORY,
    LIBRARY,
    RESTROOM,
    SUPPORTING_ROOM,
    OTHER;

    /** Human label (Indonesian) for the type badge. */
    val label: String
        get() = when (this) {
            CLASSROOM -> "Ruang Kelas"
            PRINCIPAL_TEACHER_ROOM -> "Ruang Guru"
            LABORATORY -> "Laboratorium"
            LIBRARY -> "Perpustakaan"
            RESTROOM -> "Toilet"
            SUPPORTING_ROOM -> "Ruang Penunjang"
            OTHER -> "Lainnya"
        }

    companion object {
        /** Maps the raw API string (any case) to a type; unknown/null -> [OTHER]. */
        fun fromApiKey(raw: String?): RoomType = when (raw?.trim()?.uppercase()) {
            "CLASSROOM" -> CLASSROOM
            "PRINCIPAL_TEACHER_ROOM" -> PRINCIPAL_TEACHER_ROOM
            "LABORATORY" -> LABORATORY
            "LIBRARY" -> LIBRARY
            "RESTROOM" -> RESTROOM
            "SUPPORTING_ROOM" -> SUPPORTING_ROOM
            else -> OTHER
        }
    }
}
